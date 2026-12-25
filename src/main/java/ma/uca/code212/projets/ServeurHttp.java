package ma.uca.code212.projets;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/** API JSON, page de suivi, santé et métriques, sur le serveur HTTP du JDK comme dans le kit. */
public final class ServeurHttp {
    /** Réglages de démonstration : une version lente (chantier 05) et une version malade (V3). */
    public record Options(String commit, String build, long delaiDemoMs, boolean santeOk) {}

    private record Reponse(int statut, String type, String corps) {}

    private static final Pattern ROUTE = Pattern.compile("/soumissions/(\\d{1,18})(?:/([a-z-]+))?");

    private final ServiceSoumissions service;
    private final Options options;
    private final ObjectMapper json = new ObjectMapper();
    private final Metriques metriques = new Metriques();

    public ServeurHttp(ServiceSoumissions service, Options options) {
        this.service = service;
        this.options = options;
    }

    public HttpServer demarrer(String hote, int port) throws IOException {
        var serveur = HttpServer.create(new InetSocketAddress(hote, port), 0);
        serveur.setExecutor(Executors.newFixedThreadPool(32));
        serveur.createContext("/", this::traiter);
        serveur.start();
        return serveur;
    }

    private void traiter(HttpExchange echange) throws IOException {
        long debut = System.nanoTime();
        try (echange) {
            Reponse r;
            try {
                r = router(echange);
            } catch (IllegalArgumentException | DateTimeParseException | JsonProcessingException e) {
                r = erreur(400, e.getMessage());
            } catch (NoSuchElementException e) {
                r = erreur(404, e.getMessage());
            } catch (RegleMetierException e) {
                r = erreur(409, e.getMessage());
            } catch (RuntimeException e) {
                e.printStackTrace();
                r = erreur(500, "Erreur interne");
            }
            var chemin = echange.getRequestURI().getPath();
            if (!chemin.equals("/health") && !chemin.equals("/metrics")) {
                metriques.observer(r.statut(), (System.nanoTime() - debut) / 1e9);
            }
            byte[] donnees = r.corps().getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().set("Content-Type", r.type() + "; charset=UTF-8");
            echange.sendResponseHeaders(r.statut(), donnees.length);
            echange.getResponseBody().write(donnees);
        }
    }

    private Reponse router(HttpExchange echange) throws IOException {
        var requete = echange.getRequestMethod() + " " + echange.getRequestURI().getPath();
        switch (requete) {
            case "GET /health":
                return options.santeOk() ? texte(200, "ok\n") : texte(503, "ko\n");
            case "GET /metrics":
                return texte(200, metriques.exposer());
            default:
                ralentir();
        }
        switch (requete) {
            case "GET /":
                return new Reponse(200, "text/html", PageSuivi.html(service.lister()));
            case "GET /version":
                return json(200, Map.of("commit", options.commit(), "build", options.build()));
            case "GET /soumissions":
                return json(200, service.lister().stream().map(ServeurHttp::vue).toList());
            case "GET /evenements.csv":
                return new Reponse(200, "text/csv", evenementsCsv());
            case "POST /soumissions": {
                var c = corps(echange);
                return json(201, vue(service.soumettre(texte(c, "projet"), texte(c, "revision"),
                    texte(c, "commit"), Instant.parse(texte(c, "commitLe")))));
            }
            default:
        }
        var route = ROUTE.matcher(echange.getRequestURI().getPath());
        if (!route.matches()) {
            return erreur(404, "Route inconnue");
        }
        long id = Long.parseLong(route.group(1));
        var action = route.group(2);
        if (action == null) {
            return echange.getRequestMethod().equals("GET")
                ? json(200, vue(service.trouver(id))) : erreur(405, "Méthode non autorisée");
        }
        if (!echange.getRequestMethod().equals("POST")) {
            return erreur(405, "Méthode non autorisée");
        }
        var c = corps(echange);
        return switch (action) {
            case "resultat-build" -> json(200, vue(service.enregistrerResultat(id,
                new ResultatBuild(texte(c, "commit"), entier(c, "buildNumber"), booleen(c, "passed")),
                c.path("digest").asText(null))));
            case "approbation" -> json(200, vue(service.approuver(id, texte(c, "digest"), texte(c, "par"))));
            case "recette" -> json(200, vue(service.constaterRecette(id, texte(c, "digest"), booleen(c, "sain"))));
            case "label" -> json(200, vue(service.attribuerLabel(id, texte(c, "par"))));
            default -> erreur(404, "Route inconnue");
        };
    }

    private void ralentir() {
        if (options.delaiDemoMs() > 0) {
            try {
                Thread.sleep(options.delaiDemoMs());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private String evenementsCsv() {
        var csv = new StringBuilder("projet,revision,commit,build,evenement,horodatage,digest\n");
        for (var s : service.lister()) {
            for (var e : service.evenements(s.id())) {
                csv.append(String.join(",", champCsv(s.projet()), champCsv(s.revision()), s.commitSha(),
                    s.buildNumber() == null ? "" : s.buildNumber().toString(), e.type(),
                    e.horodatage().toString(),
                    s.digestAtteste() == null ? "" : s.digestAtteste())).append('\n');
            }
        }
        return csv.toString();
    }

    private static String champCsv(String valeur) {
        return '"' + valeur.replace("\"", "\"\"") + '"';
    }

    private static Map<String, Object> vue(Soumission s) {
        var v = new LinkedHashMap<String, Object>();
        v.put("id", s.id());
        v.put("projet", s.projet());
        v.put("revision", s.revision());
        v.put("commit", s.commitSha());
        v.put("commitLe", s.commitLe().toString());
        v.put("statut", s.statut().name());
        v.put("buildNumber", s.buildNumber());
        v.put("digestAtteste", s.digestAtteste());
        v.put("digestApprouve", s.digestApprouve());
        v.put("productLabel", s.label() == null ? null : Map.of(
            "commit", s.label().commitSha(), "digest", s.label().digest(),
            "attribuePar", s.label().attribuePar(), "attribueLe", s.label().attribueLe().toString()));
        return v;
    }

    private JsonNode corps(HttpExchange echange) throws IOException {
        var corps = json.readTree(echange.getRequestBody().readNBytes(64 * 1024));
        if (!corps.isObject()) {
            throw new IllegalArgumentException("Corps JSON obligatoire");
        }
        return corps;
    }

    private static String texte(JsonNode c, String nom) {
        return verifier(c, nom, c.path(nom).isTextual()).asText();
    }

    private static int entier(JsonNode c, String nom) {
        return verifier(c, nom, c.path(nom).isInt()).asInt();
    }

    private static boolean booleen(JsonNode c, String nom) {
        return verifier(c, nom, c.path(nom).isBoolean()).asBoolean();
    }

    private static JsonNode verifier(JsonNode c, String nom, boolean valide) {
        if (!valide) {
            throw new IllegalArgumentException("Champ absent ou de mauvais type : " + nom);
        }
        return c.get(nom);
    }

    private Reponse json(int statut, Object valeur) throws JsonProcessingException {
        return new Reponse(statut, "application/json", json.writeValueAsString(valeur) + "\n");
    }

    private Reponse erreur(int statut, String message) throws JsonProcessingException {
        return json(statut, Map.of("erreur", String.valueOf(message)));
    }

    private static Reponse texte(int statut, String corps) {
        return new Reponse(statut, "text/plain", corps);
    }
}
