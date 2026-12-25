package ma.uca.code212.projets;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;

/** Petit fournisseur HTTP de test : joue le rôle de Jenkins pour GET /builds/{numero}. */
final class FournisseurResultatBuild implements AutoCloseable {
    static final String COMMIT = "9f1c2d3e4b5a69788796a5b4c3d2e1f001234567";
    private final HttpServer serveur;

    FournisseurResultatBuild() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/builds/42", echange -> {
            try (echange) {
                var corps = new LinkedHashMap<String, Object>();
                corps.put("commit", COMMIT);
                corps.put("buildNumber", 42);
                corps.put("passed", true);
                byte[] donnees = new ObjectMapper().writeValueAsBytes(corps);
                echange.getResponseHeaders().set("Content-Type", "application/json");
                echange.sendResponseHeaders(200, donnees.length);
                echange.getResponseBody().write(donnees);
            }
        });
        serveur.start();
    }

    int port() {
        return serveur.getAddress().getPort();
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
