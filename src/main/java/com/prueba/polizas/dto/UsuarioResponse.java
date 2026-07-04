package com.prueba.polizas.dto;

import com.prueba.polizas.model.Usuario;

public record UsuarioResponse(String username, String nombre, String rol) {

    public static UsuarioResponse from(Usuario usuario) {
        return new UsuarioResponse(usuario.getUsername(), usuario.getNombre(), usuario.getRol().name());
    }
}
