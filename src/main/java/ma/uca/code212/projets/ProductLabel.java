package ma.uca.code212.projets;

import java.time.Instant;

/** Décision du validateur, liée au commit et au digest de la version. */
public record ProductLabel(String commitSha, String digest, String attribuePar, Instant attribueLe) {}
