package com.prueba.polizas.controller;

import com.prueba.polizas.dto.CoreEventoRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Mock del CORE transaccional legado (exigido por el enunciado).
 * Su único propósito es registrar en logs que la operación se intentó
 * enviar al CORE.
 */
@RestController
@RequestMapping("/core-mock")
public class CoreMockController {

    private static final Logger log = LoggerFactory.getLogger(CoreMockController.class);

    @PostMapping("/evento")
    public Map<String, String> recibirEvento(@Valid @RequestBody CoreEventoRequest request) {
        log.info("[CORE-MOCK] Operación enviada al CORE -> evento: {}, polizaId: {}",
                request.evento(), request.polizaId());
        return Map.of("mensaje", "Evento registrado en el CORE (mock)");
    }
}
