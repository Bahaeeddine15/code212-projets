package ma.uca.code212.projets;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Compteurs au format texte Prometheus, sans dépendance (chantier 05). */
final class Metriques {
    private static final double[] BORNES = {0.01, 0.05, 0.1, 0.25, 0.5, 1, 2.5};
    private final long[] seaux = new long[BORNES.length];
    private final Map<Integer, Long> parCode = new TreeMap<>();
    private long total;
    private double somme;

    synchronized void observer(int code, double secondes) {
        parCode.merge(code, 1L, Long::sum);
        total++;
        somme += secondes;
        for (int i = 0; i < BORNES.length; i++) {
            if (secondes <= BORNES[i]) {
                seaux[i]++;
            }
        }
    }

    synchronized String exposer() {
        var sortie = new StringBuilder("# TYPE http_requetes_total counter\n");
        parCode.forEach((code, n) -> sortie.append("http_requetes_total{code=\"").append(code)
            .append("\"} ").append(n).append('\n'));
        sortie.append("# TYPE http_duree_secondes histogram\n");
        for (int i = 0; i < BORNES.length; i++) {
            sortie.append("http_duree_secondes_bucket{le=\"").append(BORNES[i]).append("\"} ")
                .append(seaux[i]).append('\n');
        }
        return sortie.append("http_duree_secondes_bucket{le=\"+Inf\"} ").append(total)
            .append(String.format(Locale.ROOT, "%nhttp_duree_secondes_sum %.6f%nhttp_duree_secondes_count %d%n",
                somme, total)).toString().replace("\r\n", "\n");
    }
}
