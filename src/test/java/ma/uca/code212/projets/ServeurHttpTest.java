package ma.uca.code212.projets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ServeurHttpTest {
    private HttpServer serveur;

    private void demarrer(boolean sante) throws Exception {
        var service = new ServiceSoumissions(new DepotMemoire(), Clock.systemUTC());
        serveur = new ServeurHttp(service, new ServeurHttp.Options("abc", "7", 0, sante)).demarrer("127.0.0.1", 0);
    }

    @AfterEach
    void arreter() {
        serveur.stop(0);
    }

    private HttpResponse<String> appeler(String methode, String chemin, String corps) throws Exception {
        var uri = URI.create("http://127.0.0.1:" + serveur.getAddress().getPort() + chemin);
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri)
            .method(methode, HttpRequest.BodyPublishers.ofString(corps)).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void parcoursHttpEtCodesDErreur() throws Exception {
        demarrer(true);
        assertEquals("ok\n", appeler("GET", "/health", "").body());
        var sha = "1".repeat(40);
        var corps = "{\"projet\":\"p\",\"revision\":\"V1\",\"commit\":\"" + sha + "\",\"commitLe\":\"2026-12-15T09:00:00Z\"}";
        assertEquals(201, appeler("POST", "/soumissions", corps).statusCode());
        assertEquals(409, appeler("POST", "/soumissions", corps).statusCode());
        assertEquals(400, appeler("POST", "/soumissions", "{}").statusCode());
        assertEquals(400, appeler("POST", "/soumissions", "pas du json").statusCode());
        assertEquals(404, appeler("GET", "/soumissions/99", "").statusCode());
        assertEquals(405, appeler("GET", "/soumissions/1/label", "").statusCode());
        var reponse = appeler("POST", "/soumissions/1/resultat-build",
            "{\"commit\":\"" + sha + "\",\"buildNumber\":1,\"passed\":false}");
        assertTrue(reponse.body().contains("\"statut\":\"TO_FIX\""), reponse.body());
        assertTrue(appeler("GET", "/evenements.csv", "").body().contains(",1,BUILD_KO,"));
        assertTrue(appeler("GET", "/metrics", "").body().contains("http_requetes_total{code=\"409\"} 1"));
    }

    @Test
    void versionMaladeRepond503() throws Exception {
        demarrer(false);
        assertEquals(503, appeler("GET", "/health", "").statusCode());
    }
}
