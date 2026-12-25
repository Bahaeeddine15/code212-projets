package ma.uca.code212.projets;

/** Demande bien formée mais refusée par une règle du workflow (HTTP 409). */
public class RegleMetierException extends RuntimeException {
    public RegleMetierException(String message) {
        super(message);
    }
}
