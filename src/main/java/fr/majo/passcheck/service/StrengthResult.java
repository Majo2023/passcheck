package fr.majo.passcheck.service;

import java.util.List;

public record StrengthResult(int score, StrengthLevel level, List<String> suggestions) {

    public StrengthResult {
        suggestions = List.copyOf(suggestions);
    }
}