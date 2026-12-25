package ma.uca.code212.projets;

import static org.junit.jupiter.api.Assertions.assertEquals;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Chantier 02, côté consommateur : exécute le client et génère le contrat dans contrats/. */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "jenkins-resultats", pactVersion = PactSpecVersion.V3)
class ClientResultatBuildPactTest {
    @Pact(provider = "jenkins-resultats", consumer = "code212-projets")
    RequestResponsePact resultatDuBuild(PactDslWithProvider pact) {
        return pact.given("le build 42 est terminé")
            .uponReceiving("la lecture du résultat du build 42")
            .path("/builds/42").method("GET")
            .willRespondWith().status(200)
            .body(new PactDslJsonBody()
                .stringMatcher("commit", "[0-9a-f]{40}", FournisseurResultatBuild.COMMIT)
                .integerType("buildNumber", 42)
                .booleanType("passed", true))
            .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "resultatDuBuild")
    void leClientLitLesTroisChampsDuContrat(MockServer fournisseur) throws Exception {
        var resultat = new ClientResultatBuild(URI.create(fournisseur.getUrl())).lire(42);
        assertEquals(new ResultatBuild(FournisseurResultatBuild.COMMIT, 42, true), resultat);
    }
}
