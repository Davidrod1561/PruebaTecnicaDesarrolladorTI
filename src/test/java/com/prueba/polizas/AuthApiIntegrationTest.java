package com.prueba.polizas;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas del login, la emisión de JWT y la autorización por roles.
 */
@SpringBootTest(properties = "app.core-url=http://localhost:1/core-mock/evento")
@AutoConfigureMockMvc
@Transactional
class AuthApiIntegrationTest {

    private static final String API_KEY = "123456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void loginConCredencialesValidasRetornaTokenYUsuario() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"admin\", \"password\": \"admin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyString())))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.usuario.username").value("admin"))
                .andExpect(jsonPath("$.usuario.rol").value("ADMIN"));
    }

    @Test
    void loginConPasswordIncorrectaRetorna401() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"admin\", \"password\": \"incorrecta\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginConUsuarioInexistenteRetorna401() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"nadie\", \"password\": \"loquesea\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginSinCamposObligatoriosRetorna400() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"\", \"password\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tokenInvalidoRetorna401() throws Exception {
        mockMvc.perform(get("/polizas")
                        .header("x-api-key", API_KEY)
                        .header("Authorization", "Bearer un-token-falso"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioConsultaPuedeListarPolizas() throws Exception {
        mockMvc.perform(get("/polizas")
                        .header("x-api-key", API_KEY)
                        .header("Authorization", "Bearer " + token("consulta", "consulta123")))
                .andExpect(status().isOk());
    }

    @Test
    void usuarioConsultaNoPuedeRenovarPoliza() throws Exception {
        mockMvc.perform(post("/polizas/1/renovar")
                        .header("x-api-key", API_KEY)
                        .header("Authorization", "Bearer " + token("consulta", "consulta123")))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioConsultaNoPuedeCrearPolizas() throws Exception {
        mockMvc.perform(post("/polizas")
                        .header("x-api-key", API_KEY)
                        .header("Authorization", "Bearer " + token("consulta", "consulta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\": \"COLECTIVA\", \"tomador\": \"Inmobiliaria Nueva\", \"fechaInicio\": \"2026-09-01\", " +
                                "\"vigenciaMeses\": 6, \"canonMensual\": 3000000}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void usuarioConsultaNoPuedeAgregarRiesgos() throws Exception {
        mockMvc.perform(post("/polizas/2/riesgos")
                        .header("x-api-key", API_KEY)
                        .header("Authorization", "Bearer " + token("consulta", "consulta123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccionInmueble\": \"Calle 1 # 2-3\", \"arrendatario\": \"Luis Rojas\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void authMeRetornaLosDatosDelToken() throws Exception {
        mockMvc.perform(get("/auth/me")
                        .header("Authorization", "Bearer " + token("admin", "admin123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.nombre").value("Administrador Demo"))
                .andExpect(jsonPath("$.rol").value("ADMIN"));
    }

    private String token(String username, String password) throws Exception {
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }
}
