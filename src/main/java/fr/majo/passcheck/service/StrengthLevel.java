package fr.majo.passcheck.service;

public enum StrengthLevel {
    TRES_FAIBLE, FAIBLE, MOYEN, FORT, TRES_FORT;

    public static StrengthLevel fromScore(int score) {
        if (score < 0 || score >= values().length) {
            throw new IllegalArgumentException("Score hors limites : " + score);
        }
        return values()[score];
    }
}