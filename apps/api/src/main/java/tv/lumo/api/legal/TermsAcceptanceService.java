package tv.lumo.api.legal;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tv.lumo.api.generated.model.ErrorCode;
import tv.lumo.api.generated.model.TermsAcceptanceStatus;
import tv.lumo.api.legal.LegalVersionRepository.LegalVersionRow;
import tv.lumo.api.legal.TermsAcceptanceRepository.AcceptedVersion;
import tv.lumo.api.shared.error.ApiException;

/**
 * Who has accepted the terms of use, and who should be invited to (ADR 0016).
 *
 * <p>This state invites and never refuses: no other domain reads it.
 */
@Service
public class TermsAcceptanceService {

    private static final String TERMS_OF_USE = "TERMS_OF_USE";

    private final LegalVersionRepository versions;
    private final TermsAcceptanceRepository acceptances;

    public TermsAcceptanceService(LegalVersionRepository versions, TermsAcceptanceRepository acceptances) {
        this.versions = versions;
        this.acceptances = acceptances;
    }

    /**
     * Records that the account accepted {@code versionId}, which must be the version
     * in force: an acceptance of a text someone has not seen proves nothing.
     *
     * <p>Joins the caller's transaction, so that a registration refused later on
     * leaves no acceptance behind.
     */
    public void accept(UUID userId, UUID versionId) {
        requireCurrent(versionId);
        acceptances.record(userId, versionId);
    }

    /**
     * The same refusal as {@link #accept}, for a registration: it has to happen
     * before the password is hashed and before the email is looked up, so that it
     * says nothing about the address.
     */
    public void requireCurrent(UUID versionId) {
        boolean current = versions.findPublished(TERMS_OF_USE)
                .map(row -> row.id().equals(versionId))
                .orElse(false);
        if (!current) {
            throw ApiException.conflict(ErrorCode.LEGAL_VERSION_NOT_CURRENT,
                    "This version of the terms is not the one in force");
        }
    }

    public TermsAcceptanceStatus statusOf(UUID userId) {
        Optional<LegalVersionRow> current = versions.findPublished(TERMS_OF_USE);
        Optional<AcceptedVersion> accepted = acceptances.findLatest(userId);

        TermsAcceptanceStatus status = new TermsAcceptanceStatus(acceptanceRequired(
                current.isPresent(),
                accepted.map(AcceptedVersion::version).map(OptionalInt::of).orElse(OptionalInt.empty()),
                versions.latestRequiringAcceptance(TERMS_OF_USE)));
        current.ifPresent(row -> {
            status.setCurrentVersionId(row.id());
            status.setCurrentVersion(row.version());
        });
        accepted.ifPresent(row -> {
            status.setAcceptedVersion(row.version());
            status.setAcceptedAt(row.acceptedAt());
        });
        return status;
    }

    /**
     * The rule (ADR 0016, §2). A version published without {@code requires_acceptance}
     * asks nothing of an account that has accepted before; it does not excuse one that
     * never has.
     *
     * @param inForce whether terms are in force at all
     * @param accepted the most recent version the account accepted
     * @param latestRequiring the most recent version published asking for acceptance
     */
    static boolean acceptanceRequired(boolean inForce, OptionalInt accepted, OptionalInt latestRequiring) {
        if (!inForce) {
            return false;
        }
        if (accepted.isEmpty()) {
            return true;
        }
        return latestRequiring.isPresent() && accepted.getAsInt() < latestRequiring.getAsInt();
    }
}
