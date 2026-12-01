package com.pagoflex.usuarios.dto;

public record CuentaInternaRequest(
        Long adminId,
        String nombre,
        String rut,
        String correo,
        Long rolId,
        String empresaCodigo,
        String contrasena
) {
}
