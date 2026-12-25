package ma.uca.code212.projets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Adaptateur consommateur : lit le résultat d'un build chez le fournisseur (chantier 02). */
public final class ClientResultatBuild {
    private final URI base;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json = new ObjectMapper();

    public ClientResultatBuild(URI base) {
        this.base = base;
    }

    public ResultatBuild lire(int buildNumber) throws IOException, InterruptedException {
        var requete = HttpRequest.newBuilder(base.resolve("/builds/" + buildNumber))
            .timeout(Duration.ofSeconds(5)).header("Accept", "application/json").GET().build();
        var reponse = http.send(requete, HttpResponse.BodyHandlers.ofString());
        if (reponse.statusCode() != 200) {
            throw new IOException("Résultat de build indisponible : HTTP " + reponse.statusCode());
        }
        var corps = json.readTree(reponse.body());
        return new ResultatBuild(champ(corps, "commit").asText(),
            champ(corps, "buildNumber").asInt(), champ(corps, "passed").asBoolean());
    }

    private static JsonNode champ(JsonNode corps, String nom) throws IOException {
        var valeur = corps.get(nom);
        if (valeur == null || valeur.isNull()) {
            throw new IOException("Champ absent du résultat de build : " + nom);
        }
        return valeur;
    }
}
