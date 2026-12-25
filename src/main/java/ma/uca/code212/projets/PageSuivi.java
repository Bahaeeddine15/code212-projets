package ma.uca.code212.projets;

import java.util.List;

/** Tableau de bord en lecture seule : une ligne par version. */
final class PageSuivi {
    private PageSuivi() {}

    static String html(List<Soumission> soumissions) {
        var lignes = new StringBuilder();
        for (var s : soumissions) {
            lignes.append("<tr><td>").append(e(s.projet())).append("</td><td><b>").append(e(s.revision()))
                .append("</b></td><td class='").append(s.statut()).append("'>").append(s.statut())
                .append("</td><td><code>").append(s.commitSha()).append("</code></td><td>")
                .append(s.buildNumber() == null ? "–" : "#" + s.buildNumber())
                .append("</td><td><code>").append(s.digestAtteste() == null ? "–" : s.digestAtteste())
                .append("</code></td><td>").append(s.label() == null ? "–" : "Attribué par " + e(s.label().attribuePar()))
                .append("</td></tr>");
        }
        return """
            <!doctype html><html lang="fr"><meta charset="utf-8"><title>Code 212 Projets</title>
            <style>
            body{font:15px system-ui,sans-serif;margin:2rem;color:#1c2430}
            table{border-collapse:collapse;width:100%}
            th,td{text-align:left;padding:.6rem;border-bottom:1px solid #d5dae1;vertical-align:top}
            code{font-size:12px;overflow-wrap:anywhere}
            .READY{color:#0a6b3d;font-weight:700}.TO_FIX,.DEPLOY_FAILED{color:#b3261e;font-weight:700}
            </style>
            <h1>Code 212 Projets</h1>
            <table><tr><th>Projet<th>Version<th>État<th>Commit<th>Build<th>Digest attesté<th>Product Label</tr>
            """ + lignes + "</table></html>\n";
    }

    private static String e(String texte) {
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
