package fr.majo.passcheck.web;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import fr.majo.passcheck.service.PasswordStrengthService;
import fr.majo.passcheck.service.StrengthResult;
import jakarta.validation.Valid;

@RestController
public class PassCheckController {

    private final PasswordStrengthService service;

    public PassCheckController(PasswordStrengthService service) {
        this.service = service;
    }

    @PostMapping("/api/check")
    public StrengthResult check(@Valid @RequestBody CheckRequest request) {
        return service.evaluate(request.password());
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
