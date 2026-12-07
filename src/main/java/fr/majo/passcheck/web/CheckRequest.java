package fr.majo.passcheck.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckRequest(
        @NotBlank(message = "Le mot de passe est obligatoire.")
        @Size(max = 128, message = "128 caractères maximum.")
        String password) {

    @Override
    public String toString() {
        return "CheckRequest[password=***]";
    }
}
