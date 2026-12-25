package ma.uca.code212.projets;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.UnaryOperator;

/** Cas d'usage des quatre acteurs. Les règles sont dans Soumission. */
public final class ServiceSoumissions {
    private final DepotSoumissions depot;
    private final Clock horloge;

    public ServiceSoumissions(DepotSoumissions depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
    }

    /** Équipe : soumet une révision en indiquant le SHA du commit. */
    public Soumission soumettre(String projet, String revision, String commitSha, Instant commitLe) {
        var nouvelle = Soumission.nouvelle(projet, revision, commitSha, commitLe, maintenant());
        return depot.ajouter(nouvelle, List.of(
            new Evenement("COMMIT", commitLe, commitSha),
            new Evenement("SOUMISSION", nouvelle.soumiseLe(), revision)));
    }

    /** Jenkins : publie le résultat du build, avec le digest de l'image si le build réussit. */
    public Soumission enregistrerResultat(long id, ResultatBuild resultat, String digest) {
        return etape(id, s -> s.appliquer(resultat, digest),
            resultat.passed() ? "BUILD_OK" : "BUILD_KO", "build " + resultat.buildNumber());
    }

    /** Encadrant : autorise l'image attestée. */
    public Soumission approuver(long id, String digest, String par) {
        if (par == null || par.isBlank()) {
            throw new IllegalArgumentException("Approbateur obligatoire");
        }
        return etape(id, s -> s.approuver(digest), "APPROBATION", par + " " + digest);
    }

    /** Recette : rapporte l'image réellement lancée et sa santé. */
    public Soumission constaterRecette(long id, String digestObserve, boolean sain) {
        var avant = trouver(id);
        var apres = avant.constaterRecette(digestObserve, sain);
        depot.remplacer(avant, apres, new Evenement(
            apres.statut() == Statut.READY ? "RECETTE_OK" : "RECETTE_KO", maintenant(),
            "sain=" + sain + " digest=" + digestObserve));
        return apres;
    }

    /** Validateur de démo : attribue le Product Label. */
    public Soumission attribuerLabel(long id, String par) {
        return etape(id, s -> s.labelliser(par, maintenant()), "LABEL", String.valueOf(par));
    }

    public Soumission trouver(long id) {
        return depot.trouver(id).orElseThrow(() -> new NoSuchElementException("Soumission " + id + " inconnue"));
    }

    public List<Soumission> lister() {
        return depot.lister();
    }

    public List<Evenement> evenements(long id) {
        return depot.evenements(id);
    }

    private Soumission etape(long id, UnaryOperator<Soumission> regle, String type, String detail) {
        var avant = trouver(id);
        var apres = regle.apply(avant);
        if (!apres.equals(avant)) {
            depot.remplacer(avant, apres, new Evenement(type, maintenant(), detail));
        }
        return apres;
    }

    /** PostgreSQL conserve la microseconde. */
    private Instant maintenant() {
        return horloge.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
