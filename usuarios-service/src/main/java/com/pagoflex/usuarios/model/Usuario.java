package com.pagoflex.usuarios.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, unique = true, length = 12)
    private String rut;

    @Column(nullable = false, unique = true, length = 100)
    private String correo;

    @Column(nullable = false, length = 100)
    private String contrasena;

    @Column(name = "rol_id", nullable = false)
    private Long rolId;

    @Column(name = "correo_secundario", length = 100)
    private String correoSecundario;

    @Column(length = 20)
    private String telefono;

    @Column(name = "empresa_codigo", length = 10)
    private String empresaCodigo;

    @Column(length = 200)
    private String foto;

    @Column(name = "codigo_recuperacion", length = 100)
    private String codigoRecuperacion;

    @Column(name = "codigo_vence")
    private LocalDateTime codigoVence;

    @Column(name = "intentos_recuperacion")
    private Integer intentosRecuperacion;
}
