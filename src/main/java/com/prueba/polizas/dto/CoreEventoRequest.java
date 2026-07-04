package com.prueba.polizas.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CoreEventoRequest(
        @NotBlank(message = "el evento es obligatorio")
        String evento,

        @NotNull(message = "el polizaId es obligatorio")
        Long polizaId) {
}
