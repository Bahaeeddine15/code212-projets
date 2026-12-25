package ma.uca.code212.projets;

import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Une base PostgreSQL éphémère par classe de test, détruite à la fermeture. */
final class BasePostgres implements AutoCloseable {
    private final PostgreSQLContainer conteneur = new PostgreSQLContainer("postgres:16-alpine");

    DataSource demarrer() {
        conteneur.start();
        var source = new PGSimpleDataSource();
        source.setUrl(conteneur.getJdbcUrl());
        source.setUser(conteneur.getUsername());
        source.setPassword(conteneur.getPassword());
        return source;
    }

    @Override
    public void close() {
        conteneur.stop();
    }
}
