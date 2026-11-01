package tv.lumo.api.legal;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Access to {@code legal_acceptance} (ADR 0016). Every method takes the account:
 * there is no way to read someone else's acceptances from here.
 */
@Repository
public class TermsAcceptanceRepository {

    private final JdbcClient jdbc;

    public TermsAcceptanceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Accepting twice keeps the first date: that is when the person agreed. */
    public void record(UUID userId, UUID versionId) {
        jdbc.sql("""
                INSERT INTO legal_acceptance (user_id, version_id)
                VALUES (:userId, :versionId)
                ON CONFLICT (user_id, version_id) DO NOTHING
                """)
                .param("userId", userId)
                .param("versionId", versionId)
                .update();
    }

    /** The most recent version of the terms this account accepted. */
    public Optional<AcceptedVersion> findLatest(UUID userId) {
        return jdbc.sql("""
                SELECT v.version, a.accepted_at
                  FROM legal_acceptance a
                  JOIN legal_document_version v ON v.id = a.version_id
                 WHERE a.user_id = :userId AND v.document_type = 'TERMS_OF_USE'
                 ORDER BY v.version DESC
                 LIMIT 1
                """)
                .param("userId", userId)
                .query((rs, rowNum) -> new AcceptedVersion(
                        rs.getInt("version"),
                        rs.getObject("accepted_at", OffsetDateTime.class)))
                .optional();
    }

    /** One version of the terms an account accepted. */
    public record AcceptedVersion(int version, OffsetDateTime acceptedAt) {
    }
}
