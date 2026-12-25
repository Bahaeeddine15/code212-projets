package ma.uca.code212.projets;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Dépôt du modèle de départ, utilisé par la démonstration et les tests unitaires. */
public final class DepotMemoire implements DepotSoumissions {
    private final Map<Long, Soumission> soumissions = new TreeMap<>();
    private final Map<Long, List<Evenement>> journal = new TreeMap<>();

    @Override
    public synchronized Soumission ajouter(Soumission nouvelle, List<Evenement> evenements) {
        boolean doublon = soumissions.values().stream().anyMatch(s -> s.projet().equals(nouvelle.projet())
            && (s.revision().equals(nouvelle.revision()) || s.commitSha().equals(nouvelle.commitSha())));
        if (doublon) {
            throw new RegleMetierException("Révision ou commit déjà soumis pour ce projet");
        }
        var creee = nouvelle.avecId(soumissions.size() + 1L);
        soumissions.put(creee.id(), creee);
        journal.put(creee.id(), new ArrayList<>(evenements));
        return creee;
    }

    @Override
    public synchronized Optional<Soumission> trouver(long id) {
        return Optional.ofNullable(soumissions.get(id));
    }

    @Override
    public synchronized List<Soumission> lister() {
        return List.copyOf(soumissions.values());
    }

    @Override
    public synchronized void remplacer(Soumission avant, Soumission apres, Evenement evenement) {
        if (!avant.equals(soumissions.get(avant.id()))) {
            throw new RegleMetierException("La soumission a changé entre-temps, relisez-la");
        }
        soumissions.put(apres.id(), apres);
        journal.get(apres.id()).add(evenement);
    }

    @Override
    public synchronized List<Evenement> evenements(long id) {
        return List.copyOf(journal.getOrDefault(id, List.of()));
    }
}
