package com.pagoflex.usuarios.dto;

public record ConfirmarRecuperacionRequest(String correo, String codigo, String nueva) {
}
