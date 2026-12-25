package ma.uca.code212.projets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Chantier 01 : migrations réelles et persistance sur PostgreSQL éphémère. */
class DepotPostgresIT {
    private static final BasePostgres BASE = new BasePostgres();
    private static final Instant T0 = Instant.parse("2026-12-15T09:00:00Z");
    private static final String SHA1 = "1".repeat(40);
    private static final String SHA2 = "2".repeat(40);
    private static final String DIGEST = "sha256:" + "a".repeat(64);
    private static DataSource source;

    private ServiceSoumissions service;

    @BeforeAll
    static void migrer() {
        source = BASE.demarrer();
        DepotPostgres.migrer(source);
    }

    @AfterAll
    static void arreter() {
        BASE.close();
    }

    @BeforeEach
    void vider() throws SQLException {
        sql("TRUNCATE soumission, product_label, evenement RESTART IDENTITY CASCADE");
        service = nouveauService();
    }

    /** Un nouveau service relit la base : rien ne survit en mémoire. */
    private static ServiceSoumissions nouveauService() {
        return new ServiceSoumissions(new DepotPostgres(source), Clock.systemUTC());
    }

    private static void sql(String ordre) throws SQLException {
        try (var c = source.getConnection(); var s = c.createStatement()) {
            s.execute(ordre);
        }
    }

    private Soumission v2Ready() {
        var v2 = service.soumettre("plateforme", "V2", SHA2, T0);
        service.enregistrerResultat(v2.id(), new ResultatBuild(SHA2, 5, true), DIGEST);
        service.approuver(v2.id(), DIGEST, "encadrant");
        return service.constaterRecette(v2.id(), DIGEST, true);
    }

    @Test
    void v1EtV2SontConserveesSeparement() {
        var v1 = service.soumettre("plateforme", "V1", SHA1, T0);
        service.enregistrerResultat(v1.id(), new ResultatBuild(SHA1, 4, false), null);
        var v2 = v2Ready();
        service.attribuerLabel(v2.id(), "validateur");

        var relues = nouveauService().lister();
        assertEquals(2, relues.size());
        assertEquals(Statut.TO_FIX, relues.get(0).statut());
        assertEquals(4, relues.get(0).buildNumber());
        assertEquals(SHA2, relues.get(1).commitSha());
        assertEquals(DIGEST, relues.get(1).digestApprouve());
        assertEquals(DIGEST, relues.get(1).label().digest());
    }

    @Test
    void uniciteProjetRevision() {
        service.soumettre("plateforme", "V1", SHA1, T0);
        assertThrows(RegleMetierException.class, () -> service.soumettre("plateforme", "V1", SHA2, T0));
        assertEquals(1, service.lister().size());
    }

    @Test
    void refuseLeBuildDUnAutreSha() {
        var v1 = service.soumettre("plateforme", "V1", SHA1, T0);
        assertThrows(RegleMetierException.class, () ->
            service.enregistrerResultat(v1.id(), new ResultatBuild(SHA2, 4, true), DIGEST));
        assertEquals(Statut.VERIFYING, nouveauService().trouver(v1.id()).statut());
    }

    @Test
    void repetitionDuMemeResultatSansDoublon() {
        var v1 = service.soumettre("plateforme", "V1", SHA1, T0);
        var resultat = new ResultatBuild(SHA1, 4, false);
        service.enregistrerResultat(v1.id(), resultat, null);
        nouveauService().enregistrerResultat(v1.id(), resultat, null);
        assertEquals(1, service.evenements(v1.id()).stream().filter(e -> e.type().equals("BUILD_KO")).count());
    }

    @Test
    void laBaseRefuseUnLabelSurUnAutreDigest() {
        var v2 = v2Ready();
        var autre = "sha256:" + "f".repeat(64);
        assertThrows(SQLException.class, () -> sql("INSERT INTO product_label VALUES (" + v2.id() + ", '"
            + SHA2 + "', '" + autre + "', 'x', now())"));
    }

    @Test
    void deuxEcrituresConcurrentesUneSeuleGagne() {
        var avant = service.soumettre("plateforme", "V1", SHA1, T0);
        var apres = avant.appliquer(new ResultatBuild(SHA1, 4, false), null);
        var depot = new DepotPostgres(source);
        var evenement = new Evenement("BUILD_KO", T0, "build 4");
        depot.remplacer(avant, apres, evenement);
        assertThrows(RegleMetierException.class, () -> depot.remplacer(avant, apres, evenement));
    }
}
