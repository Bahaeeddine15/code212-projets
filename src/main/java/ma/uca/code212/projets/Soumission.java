package ma.uca.code212.projets;

import java.time.Instant;
import java.util.regex.Pattern;

/**
 * Version d'un projet soumise au Centre. L'objet est immuable : chaque étape du
 * workflow renvoie une nouvelle valeur, ou lève une RegleMetierException.
 */
public record Soumission(long id, String projet, String revision, String commitSha,
                         Instant commitLe, Instant soumiseLe, Statut statut,
                         Integer buildNumber, String digestAtteste, String digestApprouve,
                         ProductLabel label) {

    private static final Pattern SHA = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern DIGEST = Pattern.compile("sha256:[0-9a-f]{64}");

    public static Soumission nouvelle(String projet, String revision, String commitSha,
                                      Instant commitLe, Instant soumiseLe) {
        exigerTexte(projet, "Projet");
        exigerTexte(revision, "Révision");
        if (commitSha == null || !SHA.matcher(commitSha).matches()) {
            throw new IllegalArgumentException("SHA de commit complet obligatoire (40 caractères hexadécimaux)");
        }
        if (commitLe == null) {
            throw new IllegalArgumentException("Date du commit obligatoire");
        }
        return new Soumission(0, projet, revision, commitSha, commitLe, soumiseLe,
            Statut.VERIFYING, null, null, null, null);
    }

    public Soumission avecId(long nouvelId) {
        return new Soumission(nouvelId, projet, revision, commitSha, commitLe, soumiseLe,
            statut, buildNumber, digestAtteste, digestApprouve, label);
    }

    /** Le même résultat répété est sans effet ; un résultat différent est refusé. */
    public Soumission appliquer(ResultatBuild resultat, String digest) {
        if (!commitSha.equals(resultat.commit())) {
            throw new RegleMetierException("Le build " + resultat.buildNumber() + " porte sur le commit "
                + resultat.commit() + ", la soumission " + revision + " sur " + commitSha);
        }
        if (resultat.passed()) {
            exigerDigest(digest);
        } else if (digest != null) {
            throw new IllegalArgumentException("Un build en échec ne publie pas d'image");
        }
        if (statut != Statut.VERIFYING) {
            boolean repetition = buildNumber != null && buildNumber == resultat.buildNumber()
                && resultat.passed() == (statut != Statut.TO_FIX)
                && java.util.Objects.equals(digest, digestAtteste);
            if (repetition) {
                return this;
            }
            throw new RegleMetierException("Résultat déjà enregistré pour " + revision
                + " (build " + buildNumber + ") : soumettez une nouvelle révision");
        }
        return passerA(resultat.passed() ? Statut.VERIFIED : Statut.TO_FIX,
            resultat.buildNumber(), digest, null, null);
    }

    public Soumission approuver(String digest) {
        exigerDigest(digest);
        exigerTransition(Statut.DEPLOYING);
        if (!digest.equals(digestAtteste)) {
            throw new RegleMetierException("Digest refusé : seule l'image attestée " + digestAtteste
                + " peut être approuvée");
        }
        return passerA(Statut.DEPLOYING, buildNumber, digestAtteste, digest, null);
    }

    /** READY exige à la fois un service sain et l'image exactement approuvée. */
    public Soumission constaterRecette(String digestObserve, boolean sain) {
        boolean conforme = sain && digestApprouve != null && digestApprouve.equals(digestObserve);
        return passerA(conforme ? Statut.READY : Statut.DEPLOY_FAILED,
            buildNumber, digestAtteste, digestApprouve, null);
    }

    public Soumission labelliser(String par, Instant le) {
        exigerTexte(par, "Validateur");
        if (statut != Statut.READY) {
            throw new RegleMetierException("Product Label refusé : " + revision + " est " + statut + ", pas READY");
        }
        if (label != null) {
            throw new RegleMetierException("Product Label déjà attribué à " + revision);
        }
        return new Soumission(id, projet, revision, commitSha, commitLe, soumiseLe, statut,
            buildNumber, digestAtteste, digestApprouve,
            new ProductLabel(commitSha, digestApprouve, par, le));
    }

    private Soumission passerA(Statut cible, Integer build, String atteste, String approuve, ProductLabel l) {
        exigerTransition(cible);
        return new Soumission(id, projet, revision, commitSha, commitLe, soumiseLe, cible,
            build, atteste, approuve, l);
    }

    private void exigerTransition(Statut cible) {
        if (!statut.peutPasserA(cible)) {
            throw new RegleMetierException("Transition interdite pour " + revision + " : " + statut + " vers " + cible);
        }
    }

    private static void exigerDigest(String digest) {
        if (digest == null || !DIGEST.matcher(digest).matches()) {
            throw new IllegalArgumentException("Digest sha256 obligatoire");
        }
    }

    private static void exigerTexte(String valeur, String nom) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(nom + " obligatoire");
        }
    }
}
