package tv.lumo.api.legal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.OptionalInt;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TermsAcceptanceRuleTest {

    private static final OptionalInt NONE = OptionalInt.empty();

    @Test
    @DisplayName("aucune condition en vigueur : rien à demander")
    void nothingInForce() {
        assertThat(TermsAcceptanceService.acceptanceRequired(false, NONE, NONE)).isFalse();
    }

    @Test
    @DisplayName("un compte qui n'a jamais accepté est invité, même sans version qui l'exige")
    void neverAccepted() {
        assertThat(TermsAcceptanceService.acceptanceRequired(true, NONE, NONE)).isTrue();
        assertThat(TermsAcceptanceService.acceptanceRequired(true, NONE, OptionalInt.of(2))).isTrue();
    }

    @Test
    @DisplayName("une version sans demande n'invite pas un compte qui a déjà accepté")
    void correctionAsksNothing() {
        assertThat(TermsAcceptanceService.acceptanceRequired(true, OptionalInt.of(1), NONE)).isFalse();
    }

    @Test
    @DisplayName("une version plus récente qui le demande invite ; la version acceptée ou une plus récente, non")
    void newerRequiringVersion() {
        assertThat(TermsAcceptanceService.acceptanceRequired(true, OptionalInt.of(1), OptionalInt.of(2))).isTrue();
        assertThat(TermsAcceptanceService.acceptanceRequired(true, OptionalInt.of(2), OptionalInt.of(2))).isFalse();
        assertThat(TermsAcceptanceService.acceptanceRequired(true, OptionalInt.of(3), OptionalInt.of(2))).isFalse();
    }
}
