package ma.uca.code212.projets;

/** Résultat publié par Jenkins : ce sont les trois champs du contrat Pact. */
public record ResultatBuild(String commit, int buildNumber, boolean passed) {}
