package com.prueba.polizas.dto;

import jakarta.validation.constraints.NotBlank;

public record CrearRiesgoRequest(
        @NotBlank(message = "la dirección del inmueble es obligatoria")
        String direccionInmueble,

        @NotBlank(message = "el arrendatario es obligatorio")
        String arrendatario) {
}
