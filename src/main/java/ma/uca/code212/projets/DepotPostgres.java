package ma.uca.code212.projets;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;

public final class DepotPostgres implements DepotSoumissions {
    private static final String LECTURE = """
        SELECT s.*, l.attribue_par, l.attribue_le, l.commit_sha AS label_commit, l.digest AS label_digest
        FROM soumission s LEFT JOIN product_label l ON l.soumission_id = s.id
        """;
    private static final String DOUBLON = "23505";

    private final DataSource source;

    public DepotPostgres(DataSource source) {
        this.source = source;
    }

    /** Applique les migrations Flyway ; une migration défectueuse lève une exception. */
    public static void migrer(DataSource source) {
        Flyway.configure().dataSource(source).load().migrate();
    }

    @Override
    public Soumission ajouter(Soumission n, List<Evenement> evenements) {
        return transaction(c -> {
            try (var ps = c.prepareStatement("""
                    INSERT INTO soumission (projet, revision, commit_sha, commit_le, soumise_le, statut)
                    VALUES (?, ?, ?, ?, ?, ?) RETURNING id""")) {
                ps.setString(1, n.projet());
                ps.setString(2, n.revision());
                ps.setString(3, n.commitSha());
                ps.setObject(4, date(n.commitLe()));
                ps.setObject(5, date(n.soumiseLe()));
                ps.setString(6, n.statut().name());
                try (var rs = ps.executeQuery()) {
                    rs.next();
                    var creee = n.avecId(rs.getLong(1));
                    for (var e : evenements) {
                        journaliser(c, creee.id(), e);
                    }
                    return creee;
                }
            }
        });
    }

    @Override
    public Optional<Soumission> trouver(long id) {
        return transaction(c -> {
            try (var ps = c.prepareStatement(LECTURE + "WHERE s.id = ?")) {
                ps.setLong(1, id);
                return lire(ps).stream().findFirst();
            }
        });
    }

    @Override
    public List<Soumission> lister() {
        return transaction(c -> {
            try (var ps = c.prepareStatement(LECTURE + "ORDER BY s.id")) {
                return lire(ps);
            }
        });
    }

    @Override
    public void remplacer(Soumission avant, Soumission apres, Evenement evenement) {
        transaction(c -> {
            try (var ps = c.prepareStatement("""
                    UPDATE soumission SET statut = ?, build_numero = ?, digest_atteste = ?, digest_approuve = ?
                    WHERE id = ? AND statut = ?""")) {
                ps.setString(1, apres.statut().name());
                ps.setObject(2, apres.buildNumber(), java.sql.Types.INTEGER);
                ps.setString(3, apres.digestAtteste());
                ps.setString(4, apres.digestApprouve());
                ps.setLong(5, avant.id());
                ps.setString(6, avant.statut().name());
                if (ps.executeUpdate() != 1) {
                    throw new RegleMetierException("La soumission a changé entre-temps, relisez-la");
                }
            }
            if (apres.label() != null && avant.label() == null) {
                insererLabel(c, apres.id(), apres.label());
            }
            journaliser(c, apres.id(), evenement);
            return null;
        });
    }

    @Override
    public List<Evenement> evenements(long id) {
        return transaction(c -> {
            try (var ps = c.prepareStatement(
                    "SELECT type, horodatage, detail FROM evenement WHERE soumission_id = ? ORDER BY id")) {
                ps.setLong(1, id);
                var liste = new ArrayList<Evenement>();
                try (var rs = ps.executeQuery()) {
                    while (rs.next()) {
                        liste.add(new Evenement(rs.getString(1), instant(rs, "horodatage"), rs.getString(3)));
                    }
                }
                return liste;
            }
        });
    }

    private static void insererLabel(Connection c, long id, ProductLabel l) throws SQLException {
        try (var ps = c.prepareStatement("INSERT INTO product_label VALUES (?, ?, ?, ?, ?)")) {
            ps.setLong(1, id);
            ps.setString(2, l.commitSha());
            ps.setString(3, l.digest());
            ps.setString(4, l.attribuePar());
            ps.setObject(5, date(l.attribueLe()));
            ps.executeUpdate();
        }
    }

    private static void journaliser(Connection c, long id, Evenement e) throws SQLException {
        try (var ps = c.prepareStatement(
                "INSERT INTO evenement (soumission_id, type, horodatage, detail) VALUES (?, ?, ?, ?)")) {
            ps.setLong(1, id);
            ps.setString(2, e.type());
            ps.setObject(3, date(e.horodatage()));
            ps.setString(4, e.detail());
            ps.executeUpdate();
        }
    }

    private static List<Soumission> lire(PreparedStatement ps) throws SQLException {
        var liste = new ArrayList<Soumission>();
        try (var rs = ps.executeQuery()) {
            while (rs.next()) {
                var label = rs.getString("attribue_par") == null ? null
                    : new ProductLabel(rs.getString("label_commit"), rs.getString("label_digest"),
                        rs.getString("attribue_par"), instant(rs, "attribue_le"));
                liste.add(new Soumission(rs.getLong("id"), rs.getString("projet"), rs.getString("revision"),
                    rs.getString("commit_sha"), instant(rs, "commit_le"), instant(rs, "soumise_le"),
                    Statut.valueOf(rs.getString("statut")), rs.getObject("build_numero", Integer.class),
                    rs.getString("digest_atteste"), rs.getString("digest_approuve"), label));
            }
        }
        return liste;
    }

    private static OffsetDateTime date(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet rs, String colonne) throws SQLException {
        return rs.getObject(colonne, OffsetDateTime.class).toInstant();
    }

    private interface Travail<T> {
        T executer(Connection c) throws SQLException;
    }

    private <T> T transaction(Travail<T> travail) {
        try (var c = source.getConnection()) {
            c.setAutoCommit(false);
            try {
                T resultat = travail.executer(c);
                c.commit();
                return resultat;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (DOUBLON.equals(e.getSQLState())) {
                throw new RegleMetierException("Révision, commit ou label déjà enregistré pour ce projet");
            }
            throw new IllegalStateException("Erreur PostgreSQL : " + e.getMessage(), e);
        }
    }
}
