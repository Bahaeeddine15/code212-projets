package ma.uca.code212.projets;

import java.util.List;
import java.util.Optional;

public interface DepotSoumissions {
    /** Refuse un doublon projet/révision ou projet/commit. */
    Soumission ajouter(Soumission nouvelle, List<Evenement> evenements);

    Optional<Soumission> trouver(long id);

    List<Soumission> lister();

    /** Enregistre l'étape si l'état n'a pas changé depuis la lecture de {@code avant}. */
    void remplacer(Soumission avant, Soumission apres, Evenement evenement);

    List<Evenement> evenements(long id);
}
