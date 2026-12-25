package ma.uca.code212.projets;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/** Chantier 02, côté fournisseur : rejoue le contrat contre le fournisseur HTTP de test. */
@Tag("contrat")
@Provider("jenkins-resultats")
@PactFolder("contrats")
class ContratFournisseurIT {
    private FournisseurResultatBuild fournisseur;

    @BeforeEach
    void demarrer(PactVerificationContext contexte) throws Exception {
        fournisseur = new FournisseurResultatBuild();
        contexte.setTarget(new HttpTestTarget("127.0.0.1", fournisseur.port()));
    }

    @AfterEach
    void arreter() {
        fournisseur.close();
    }

    @State("le build 42 est terminé")
    void build42Termine() {
        // Le fournisseur de test connaît toujours le build 42.
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void respecteLeContrat(PactVerificationContext contexte) {
        contexte.verifyInteraction();
    }
}
