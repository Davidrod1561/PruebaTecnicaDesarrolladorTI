package com.prueba.polizas.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;

/**
 * Cuerpo opcional de la renovación. Si no se envía (o no trae ipcPorcentaje),
 * se aplica el IPC por defecto configurado en app.ipc-por-defecto.
 */
public record RenovarRequest(
        @DecimalMin(value = "0.0", inclusive = false, message = "el IPC debe ser mayor que 0")
        @Digits(integer = 3, fraction = 2, message = "el IPC admite máximo 3 enteros y 2 decimales")
        BigDecimal ipcPorcentaje) {
}
