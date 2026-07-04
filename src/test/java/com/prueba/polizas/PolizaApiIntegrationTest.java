package com.prueba.polizas;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de integración de la API de negocio (filtro de API key y seguridad
 * JWT incluidos) sobre la semilla de data.sql. Cada prueba corre en una
 * transacción que se revierte, así que son independientes entre sí.
 */
@SpringBootTest(properties = "app.core-url=http://localhost:1/core-mock/evento")
@AutoConfigureMockMvc
@Transactional
class PolizaApiIntegrationTest {

    private static final String API_KEY = "123456";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String tokenAdmin;

    @BeforeEach
    void obtenerToken() throws Exception {
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"admin\", \"password\": \"admin123\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        tokenAdmin = objectMapper.readTree(body).get("token").asText();
    }

    @Test
    void peticionSinTokenNiApiKeyRetorna401() throws Exception {
        mockMvc.perform(get("/polizas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void peticionConTokenPeroSinApiKeyRetorna401() throws Exception {
        mockMvc.perform(get("/polizas")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void listarPolizasRetornaLaSemilla() throws Exception {
        mockMvc.perform(autenticado(get("/polizas")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void listarPolizasFiltraPorTipoYEstado() throws Exception {
        mockMvc.perform(autenticado(get("/polizas")
                        .param("tipo", "INDIVIDUAL")
                        .param("estado", "ACTIVA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].numeroPoliza").value("POL-001"));
    }

    @Test
    void listarRiesgosDeUnaPoliza() throws Exception {
        mockMvc.perform(autenticado(get("/polizas/2/riesgos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void listarRiesgosDePolizaInexistenteRetorna404() throws Exception {
        mockMvc.perform(autenticado(get("/polizas/999/riesgos")))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCreaPolizaIndividualQueNaceConSuRiesgo() throws Exception {
        mockMvc.perform(autenticado(post("/polizas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\": \"INDIVIDUAL\", \"tomador\": \"Laura Peña\", \"fechaInicio\": \"2026-08-01\", " +
                                "\"vigenciaMeses\": 12, \"canonMensual\": 1500000, \"direccionInmueble\": \"Calle 50 # 10-20, Bogotá\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroPoliza", startsWith("POL-")))
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.prima").value(18000000.00))
                .andExpect(jsonPath("$.cantidadRiesgos").value(1));
    }

    @Test
    void adminCreaPolizaColectivaSinRiesgosIniciales() throws Exception {
        mockMvc.perform(autenticado(post("/polizas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\": \"COLECTIVA\", \"tomador\": \"Inmobiliaria Nueva\", \"fechaInicio\": \"2026-09-01\", " +
                                "\"vigenciaMeses\": 6, \"canonMensual\": 3000000}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVA"))
                .andExpect(jsonPath("$.cantidadRiesgos").value(0));
    }

    @Test
    void crearPolizaIndividualSinDireccionRetorna409() throws Exception {
        mockMvc.perform(autenticado(post("/polizas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\": \"INDIVIDUAL\", \"tomador\": \"Laura Peña\", \"fechaInicio\": \"2026-08-01\", " +
                                "\"vigenciaMeses\": 12, \"canonMensual\": 1500000}"))
                .andExpect(status().isConflict());
    }

    @Test
    void crearPolizaConDatosIncompletosRetorna400() throws Exception {
        mockMvc.perform(autenticado(post("/polizas"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tipo\": \"INDIVIDUAL\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void renovarPolizaActivaAplicaIpcYCambiaEstado() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/1/renovar"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ipcPorcentaje\": 10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RENOVADA"))
                .andExpect(jsonPath("$.canonMensual").value(1100000.00))
                .andExpect(jsonPath("$.prima").value(13200000.00));
    }

    @Test
    void renovarSinCuerpoUsaIpcPorDefecto() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/4/renovar")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("RENOVADA"));
    }

    @Test
    void renovarPolizaCanceladaRetorna409() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/3/renovar")))
                .andExpect(status().isConflict());
    }

    @Test
    void agregarRiesgoAPolizaColectivaRetorna201() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/2/riesgos"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccionInmueble\": \"Calle 100 # 8A-55, Bogotá\", \"arrendatario\": \"Camilo Duarte\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("ACTIVO"))
                .andExpect(jsonPath("$.polizaId").value(2));
    }

    @Test
    void agregarRiesgoAPolizaIndividualRetorna409() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/1/riesgos"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccionInmueble\": \"Calle 45 # 13-25\", \"arrendatario\": \"Luis Rojas\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void agregarRiesgoSinDatosObligatoriosRetorna400() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/2/riesgos"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccionInmueble\": \"\", \"arrendatario\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelarPolizaCancelaTodosSusRiesgos() throws Exception {
        mockMvc.perform(autenticado(post("/polizas/2/cancelar")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADA"));

        mockMvc.perform(autenticado(get("/polizas/2/riesgos")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].estado", everyItem(is("CANCELADO"))));
    }

    @Test
    void cancelarUnRiesgoPuntual() throws Exception {
        mockMvc.perform(autenticado(post("/riesgos/2/cancelar")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"));
    }

    @Test
    void cancelarRiesgoYaCanceladoRetorna409() throws Exception {
        mockMvc.perform(autenticado(post("/riesgos/5/cancelar")))
                .andExpect(status().isConflict());
    }

    @Test
    void coreMockRegistraElEvento() throws Exception {
        mockMvc.perform(post("/core-mock/evento")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evento\": \"ACTUALIZACION\", \"polizaId\": 555}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").value("Evento registrado en el CORE (mock)"));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder autenticado(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder) {
        return builder
                .header("x-api-key", API_KEY)
                .header("Authorization", "Bearer " + tokenAdmin);
    }
}
