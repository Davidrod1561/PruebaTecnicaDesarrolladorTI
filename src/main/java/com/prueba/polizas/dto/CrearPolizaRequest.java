package com.prueba.polizas.dto;

import com.prueba.polizas.model.TipoPoliza;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Creación de póliza. La prima no se recibe: se calcula como canon mensual x
 * meses de vigencia (regla del negocio). Para pólizas individuales es
 * obligatoria la dirección del inmueble, porque nacen con su único riesgo.
 */
public record CrearPolizaRequest(
        @NotNull(message = "el tipo es obligatorio (INDIVIDUAL o COLECTIVA)")
        TipoPoliza tipo,

        @NotBlank(message = "el tomador es obligatorio")
        String tomador,

        @NotNull(message = "la fecha de inicio es obligatoria")
        LocalDate fechaInicio,

        @NotNull(message = "la vigencia en meses es obligatoria")
        @Min(value = 1, message = "la vigencia mínima es 1 mes")
        @Max(value = 120, message = "la vigencia máxima es 120 meses")
        Integer vigenciaMeses,

        @NotNull(message = "el canon mensual es obligatorio")
        @DecimalMin(value = "0.0", inclusive = false, message = "el canon mensual debe ser mayor que 0")
        @Digits(integer = 13, fraction = 2, message = "el canon admite máximo 2 decimales")
        BigDecimal canonMensual,

        String direccionInmueble) {
}
