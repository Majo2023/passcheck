package fr.majo.passcheck.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class PasswordStrengthServiceTest {

    // Registre en mémoire : permet de lire les compteurs sans Prometheus
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final PasswordStrengthService service = new PasswordStrengthService(registry);

    @Test
    void chaqueEvaluationIncrementeLeCompteurDeSonNiveau() {
        service.evaluate("azerty");
        service.evaluate("azerty");
        service.evaluate("Abcdefghijk1!");

        assertThat(compteur("TRES_FAIBLE")).isEqualTo(2.0);
        assertThat(compteur("TRES_FORT")).isEqualTo(1.0);
        assertThat(compteur("MOYEN")).isZero();
    }

    @Test
    void leMotDePasseNeSertJamaisDEtiquette() {
        service.evaluate("Secret123!");

        assertThat(registry.getMeters()).allSatisfy(meter ->
                assertThat(meter.getId().getTags()).allSatisfy(tag -> {
                    assertThat(tag.getKey()).isEqualTo("level");
                    assertThat(tag.getValue()).doesNotContain("Secret123!");
                }));
    }

    private double compteur(String level) {
        return registry.get("passcheck.checks").tag("level", level).counter().count();
    }

    @Test
    void unMotDePasseCourantEstTresFaible() {
        StrengthResult result = service.evaluate("Azerty");

        assertThat(result.score()).isZero();
        assertThat(result.level()).isEqualTo(StrengthLevel.TRES_FAIBLE);
        assertThat(result.suggestions()).hasSize(1);
    }

    @ParameterizedTest(name = "{0} -> {2}")
    @CsvSource({
            "abc,           0, TRES_FAIBLE",
            "abcdefgh,      1, FAIBLE",
            "Abcdefgh1,     2, MOYEN",
            "Abcdefgh1!,    3, FORT",
            "Abcdefghijk1!, 4, TRES_FORT"
    })
    void leScoreDependDeLaLongueurEtDeLaVariete(String password, int score, StrengthLevel level) {
        StrengthResult result = service.evaluate(password);

        assertThat(result.score()).isEqualTo(score);
        assertThat(result.level()).isEqualTo(level);
    }

    @Test
    void unMotDePasseCourtRecoitDesConseils() {
        assertThat(service.evaluate("abc").suggestions())
                .contains("Utilise au moins 8 caractères.", "Ajoute des majuscules.");
    }

    @Test
    void unMotDePasseTresFortNeRecoitAucunConseil() {
        assertThat(service.evaluate("Abcdefghijk1!").suggestions()).isEmpty();
    }

    @Test
    void unScoreHorsLimitesEstRefuse() {
        assertThatThrownBy(() -> StrengthLevel.fromScore(5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StrengthLevel.fromScore(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}