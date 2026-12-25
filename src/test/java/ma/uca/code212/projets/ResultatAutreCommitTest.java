package ma.uca.code212.projets;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Test métier distinct du contrat : une réponse bien formée peut porter sur un autre commit. */
class ResultatAutreCommitTest {
    @Test
    void reponseConformeAuContratMaisSurUnAutreShaEstRefusee() throws Exception {
        var service = new ServiceSoumissions(new DepotMemoire(), Clock.systemUTC());
        var v1 = service.soumettre("plateforme", "V1", "1".repeat(40), Instant.now());
        var corps = ("{\"commit\":\"" + "2".repeat(40) + "\",\"buildNumber\":42,\"passed\":true}").getBytes();
        var serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/builds/42", echange -> {
            try (echange) {
                echange.sendResponseHeaders(200, corps.length);
                echange.getResponseBody().write(corps);
            }
        });
        serveur.start();
        try {
            var resultat = new ClientResultatBuild(
                URI.create("http://127.0.0.1:" + serveur.getAddress().getPort())).lire(42);
            assertThrows(RegleMetierException.class, () ->
                service.enregistrerResultat(v1.id(), resultat, "sha256:" + "a".repeat(64)));
        } finally {
            serveur.stop(0);
        }
    }
}
