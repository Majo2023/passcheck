package fr.majo.passcheck;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * La liste blanche Actuator est une règle de sécurité : ce test la fige.
 * Si quelqu'un remet include=* (ou ajoute env, heapdump...), le build échoue.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureMetrics // en test, Spring Boot désactive l'export Prometheus par défaut
class ActuatorExpositionTest {

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/health/liveness", "/actuator/health/readiness"})
    void lesSondesKubernetesRepondentUp(String sonde) throws Exception {
        mockMvc.perform(get(sonde))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void lesMetriquesPrometheusContiennentLeCompteurMetier() throws Exception {
        mockMvc.perform(post("/api/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"azerty\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("passcheck_checks_total{")))
                .andExpect(content().string(containsString("level=\"TRES_FAIBLE\"")))
                .andExpect(content().string(containsString("application=\"passcheck\"")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/env", "/actuator/beans", "/actuator/heapdump",
            "/actuator/configprops", "/actuator/loggers", "/actuator/threaddump"})
    void lesEndpointsSensiblesNeSontPasExposes(String endpoint) throws Exception {
        mockMvc.perform(get(endpoint))
                .andExpect(status().isNotFound());
    }
}
