package ma.uca.code212.projets;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.postgresql.ds.PGSimpleDataSource;

public final class Application {
    private Application() {}

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("demo")) {
            demonstration();
            return;
        }
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        var options = new ServeurHttp.Options(env("APP_COMMIT", "local"), env("APP_BUILD", "local"),
            Long.parseLong(env("DELAI_DEMO_MS", "0")), !env("SANTE_DEMO", "ok").equals("ko"));
        var service = new ServiceSoumissions(depot(), Clock.systemUTC());
        // 127.0.0.1 par défaut, comme le kit ; l'image Docker fixe HOTE=0.0.0.0.
        var serveur = new ServeurHttp(service, options).demarrer(env("HOTE", "127.0.0.1"), port);
        System.out.println("Code 212 Projets : port " + serveur.getAddress().getPort());
    }

    private static DepotSoumissions depot() {
        var url = env("DB_URL", "");
        if (url.isEmpty()) {
            System.out.println("DB_URL absent : stockage en mémoire");
            return new DepotMemoire();
        }
        var source = new PGSimpleDataSource();
        source.setUrl(url);
        source.setUser(env("DB_USER", "code212"));
        source.setPassword(env("DB_PASSWORD", ""));
        DepotPostgres.migrer(source);
        return new DepotPostgres(source);
    }

    /** Parcours V1/V2 en mémoire, avec des identifiants fictifs. */
    private static void demonstration() {
        var service = new ServiceSoumissions(new DepotMemoire(), Clock.systemUTC());
        var digest = "sha256:" + "b".repeat(64);
        var v1 = afficher(service.soumettre("demo", "V1", "1".repeat(40), Instant.now()));
        afficher(service.enregistrerResultat(v1.id(), new ResultatBuild(v1.commitSha(), 1, false), null));
        var v2 = afficher(service.soumettre("demo", "V2", "2".repeat(40), Instant.now()));
        afficher(service.enregistrerResultat(v2.id(), new ResultatBuild(v2.commitSha(), 2, true), digest));
        afficher(service.approuver(v2.id(), digest, "encadrant"));
        afficher(service.constaterRecette(v2.id(), digest, true));
        afficher(service.attribuerLabel(v2.id(), "validateur"));
    }

    private static Soumission afficher(Soumission s) {
        System.out.println(s.revision() + " " + s.statut() + (s.label() == null ? "" : " + Product Label"));
        return s;
    }

    private static String env(String nom, String defaut) {
        var valeur = System.getenv(nom);
        return valeur == null || valeur.isBlank() ? defaut : valeur;
    }
}
