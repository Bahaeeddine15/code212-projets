package ma.uca.code212.projets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ServiceSoumissionsTest {
    private static final Instant T0 = Instant.parse("2026-12-15T09:00:00Z");
    private static final String SHA1 = "1".repeat(40);
    private static final String SHA2 = "2".repeat(40);
    private static final String DIGEST = "sha256:" + "a".repeat(64);
    private static final String AUTRE_DIGEST = "sha256:" + "f".repeat(64);

    private final ServiceSoumissions service =
        new ServiceSoumissions(new DepotMemoire(), Clock.fixed(T0, ZoneOffset.UTC));

    private Soumission v2Verifiee() {
        var v2 = service.soumettre("plateforme", "V2", SHA2, T0);
        return service.enregistrerResultat(v2.id(), new ResultatBuild(SHA2, 2, true), DIGEST);
    }

    @Test
    void v1EchoueEtV2EstVerifieeSeparement() {
        var v1 = service.soumettre("plateforme", "V1", SHA1, T0);
        assertEquals(Statut.VERIFYING, v1.statut());
        service.enregistrerResultat(v1.id(), new ResultatBuild(SHA1, 1, false), null);
        var v2 = v2Verifiee();
        assertEquals(Statut.TO_FIX, service.trouver(v1.id()).statut());
        assertEquals(Statut.VERIFIED, service.trouver(v2.id()).statut());
    }

    @Test
    void refuseLeResultatDUnAutreCommit() {
        var v1 = service.soumettre("plateforme", "V1", SHA1, T0);
        assertThrows(RegleMetierException.class, () ->
            service.enregistrerResultat(v1.id(), new ResultatBuild(SHA2, 1, true), DIGEST));
        assertEquals(Statut.VERIFYING, service.trouver(v1.id()).statut());
    }

    @Test
    void seulLeDigestAttestePeutEtreApprouve() {
        var v2 = v2Verifiee();
        assertThrows(RegleMetierException.class, () -> service.approuver(v2.id(), AUTRE_DIGEST, "encadrant"));
        assertEquals(Statut.DEPLOYING, service.approuver(v2.id(), DIGEST, "encadrant").statut());
    }

    @Test
    void recetteMaladeOuImageDifferenteDonneDeployFailed() {
        var v2 = v2Verifiee();
        service.approuver(v2.id(), DIGEST, "encadrant");
        assertEquals(Statut.DEPLOY_FAILED, service.constaterRecette(v2.id(), AUTRE_DIGEST, true).statut());

        var v3 = service.soumettre("plateforme", "V3", "3".repeat(40), T0);
        service.enregistrerResultat(v3.id(), new ResultatBuild(v3.commitSha(), 3, true), DIGEST);
        service.approuver(v3.id(), DIGEST, "encadrant");
        assertEquals(Statut.DEPLOY_FAILED, service.constaterRecette(v3.id(), DIGEST, false).statut());
        assertThrows(RegleMetierException.class, () -> service.attribuerLabel(v3.id(), "validateur"));
    }

    @Test
    void labelReserveAUneVersionReadyEtLieAuCommitEtAuDigest() {
        var v2 = v2Verifiee();
        assertThrows(RegleMetierException.class, () -> service.attribuerLabel(v2.id(), "validateur"));
        service.approuver(v2.id(), DIGEST, "encadrant");
        assertEquals(Statut.READY, service.constaterRecette(v2.id(), DIGEST, true).statut());
        var label = service.attribuerLabel(v2.id(), "validateur").label();
        assertEquals(SHA2, label.commitSha());
        assertEquals(DIGEST, label.digest());
    }

    @Test
    void memeResultatRepeteEstSansEffetEtResultatContradictoireEstRefuse() {
        var v2 = v2Verifiee();
        int avant = service.evenements(v2.id()).size();
        assertEquals(v2, service.enregistrerResultat(v2.id(), new ResultatBuild(SHA2, 2, true), DIGEST));
        assertEquals(avant, service.evenements(v2.id()).size());
        assertThrows(RegleMetierException.class, () ->
            service.enregistrerResultat(v2.id(), new ResultatBuild(SHA2, 2, false), null));
    }

    @Test
    void refuseUnDoublonDeRevisionEtUnShaIncomplet() {
        service.soumettre("plateforme", "V1", SHA1, T0);
        assertThrows(RegleMetierException.class, () -> service.soumettre("plateforme", "V1", SHA2, T0));
        assertThrows(IllegalArgumentException.class, () -> service.soumettre("plateforme", "V2", "abc123", T0));
        assertNull(service.soumettre("autre-projet", "V1", SHA1, T0).buildNumber());
    }
}
