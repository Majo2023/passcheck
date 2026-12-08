package fr.majo.passcheck.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import fr.majo.passcheck.service.PasswordStrengthService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@WebMvcTest(PassCheckController.class)
@Import({PasswordStrengthService.class, SimpleMeterRegistry.class})
@ExtendWith(OutputCaptureExtension.class)
class PassCheckControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unMotDePasseCourantObtientZero() throws Exception {
        mockMvc.perform(post("/api/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"azerty\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(0))
                .andExpect(jsonPath("$.level").value("TRES_FAIBLE"));
    }

    @Test
    void unMotDePasseVideEstRefuse() throws Exception {
        mockMvc.perform(post("/api/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0]").value("Le mot de passe est obligatoire."));
    }

    @Test
    void unMotDePasseTropLongEstRefuseSansFuiterDansLesLogs(CapturedOutput output) throws Exception {
        String tropLong = "Secret!" + "a".repeat(130);
        mockMvc.perform(post("/api/check")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + tropLong + "\"}"))
                .andExpect(status().isBadRequest());

        assertThat(output).doesNotContain(tropLong);
    }

    @Test
    void healthRepondUp() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void leMotDePasseNApparaitPasDansToString() {
        assertThat(new CheckRequest("Secret123!").toString()).doesNotContain("Secret123!");
    }
}