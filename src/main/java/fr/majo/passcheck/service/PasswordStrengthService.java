package fr.majo.passcheck.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;

@Service
public class PasswordStrengthService {

    private static final Set<String> COMMON_PASSWORDS = Set.of(
            "password", "motdepasse", "azerty", "qwerty", "123456", "12345678",
            "123456789", "000000", "admin", "bonjour", "soleil", "iloveyou");

    public StrengthResult evaluate(String password) {
        Objects.requireNonNull(password, "password");

        if (COMMON_PASSWORDS.contains(password.toLowerCase(Locale.ROOT))) {
            return new StrengthResult(0, StrengthLevel.TRES_FAIBLE,
                    List.of("Ce mot de passe fait partie des plus utilisés : choisis-en un autre."));
        }

        List<String> suggestions = new ArrayList<>();
        int points = 0;

        // Longueur : jusqu'à 2 points
        if (password.length() >= 8) {
            points++;
        } else {
            suggestions.add("Utilise au moins 8 caractères.");
        }
        if (password.length() >= 12) {
            points++;
        } else {
            suggestions.add("Vise 12 caractères ou plus.");
        }

        // Variété : 1 point par famille de caractères (jusqu'à 4)
        points += check(password.chars().anyMatch(Character::isLowerCase), "Ajoute des minuscules.", suggestions);
        points += check(password.chars().anyMatch(Character::isUpperCase), "Ajoute des majuscules.", suggestions);
        points += check(password.chars().anyMatch(Character::isDigit), "Ajoute des chiffres.", suggestions);
        points += check(password.chars().anyMatch(c -> !Character.isLetterOrDigit(c)),
                "Ajoute des symboles (!, ?, #...).", suggestions);

        int score = toScore(points);
        return new StrengthResult(score, StrengthLevel.fromScore(score), suggestions);
    }

    private static int check(boolean present, String suggestion, List<String> suggestions) {
        if (present) {
            return 1;
        }
        suggestions.add(suggestion);
        return 0;
    }

    // 0 à 6 points -> score de 0 à 4
    private static int toScore(int points) {
        return switch (points) {
            case 0, 1 -> 0;
            case 2 -> 1;
            case 3, 4 -> 2;
            case 5 -> 3;
            default -> 4;
        };
    }
}