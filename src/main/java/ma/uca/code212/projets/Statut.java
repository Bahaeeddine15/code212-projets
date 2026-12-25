package ma.uca.code212.projets;

import java.util.Set;

/** États d'une version soumise et transitions autorisées. */
public enum Statut {
    VERIFYING, TO_FIX, VERIFIED, DEPLOYING, READY, DEPLOY_FAILED;

    private Set<Statut> suivants() {
        return switch (this) {
            case VERIFYING -> Set.of(TO_FIX, VERIFIED);
            case VERIFIED -> Set.of(DEPLOYING);
            case DEPLOYING -> Set.of(READY, DEPLOY_FAILED);
            case TO_FIX, READY, DEPLOY_FAILED -> Set.of();
        };
    }

    public boolean peutPasserA(Statut cible) {
        return suivants().contains(cible);
    }
}
