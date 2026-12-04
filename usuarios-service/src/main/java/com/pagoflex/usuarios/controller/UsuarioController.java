package com.pagoflex.usuarios.controller;

import com.pagoflex.usuarios.dto.ActualizarUsuarioRequest;
import com.pagoflex.usuarios.dto.CambiarContrasenaRequest;
import com.pagoflex.usuarios.dto.ConfirmarRecuperacionRequest;
import com.pagoflex.usuarios.dto.ContactoRequest;
import com.pagoflex.usuarios.dto.CuentaInternaRequest;
import com.pagoflex.usuarios.dto.FotoArchivo;
import com.pagoflex.usuarios.dto.LoginRequest;
import com.pagoflex.usuarios.dto.RecuperacionRequest;
import com.pagoflex.usuarios.dto.RecuperacionResponse;
import com.pagoflex.usuarios.dto.RegistroRequest;
import com.pagoflex.usuarios.dto.TitularResponse;
import com.pagoflex.usuarios.dto.UsuarioResponse;
import com.pagoflex.usuarios.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
@Tag(name = "Usuarios", description = "Cuentas, inicio de sesión y perfil")
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping("/{id}")
    @Operation(summary = "Obtiene una cuenta por su id")
    public UsuarioResponse obtener(@PathVariable Long id) {
        return usuarioService.obtener(id);
    }

    @GetMapping("/titular")
    @Operation(summary = "Busca el titular de un RUT")
    public TitularResponse buscarTitular(@RequestParam String rut) {
        return usuarioService.buscarTitular(rut);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra una cuenta nueva de usuario final")
    public UsuarioResponse registrar(@RequestBody RegistroRequest datos) {
        return usuarioService.registrar(datos);
    }

    @PostMapping("/internos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "El administrador crea una cuenta de ejecutivo o de agente")
    public UsuarioResponse crearCuentaInterna(@RequestBody CuentaInternaRequest datos) {
        return usuarioService.crearCuentaInterna(datos);
    }

    @GetMapping("/internos")
    @Operation(summary = "El administrador lista las cuentas de ejecutivos y agentes")
    public List<UsuarioResponse> listarCuentasInternas(@RequestParam Long adminId) {
        return usuarioService.listarCuentasInternas(adminId);
    }

    @PostMapping("/login")
    @Operation(summary = "Inicia sesión con correo y contraseña")
    public UsuarioResponse iniciarSesion(@RequestBody LoginRequest datos) {
        return usuarioService.iniciarSesion(datos);
    }

    @PostMapping("/recuperacion")
    @Operation(summary = "Genera un código para recuperar la contraseña (el envío por correo está simulado)")
    public RecuperacionResponse solicitarRecuperacion(@RequestBody RecuperacionRequest datos) {
        return usuarioService.solicitarRecuperacion(datos);
    }

    @PostMapping("/recuperacion/confirmar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cambia la contraseña con el código de recuperación")
    public void confirmarRecuperacion(@RequestBody ConfirmarRecuperacionRequest datos) {
        usuarioService.confirmarRecuperacion(datos);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualiza el nombre y el correo de una cuenta")
    public UsuarioResponse actualizar(@PathVariable Long id, @RequestBody ActualizarUsuarioRequest datos) {
        return usuarioService.actualizar(id, datos);
    }

    @PutMapping("/{id}/contacto")
    @Operation(summary = "Guarda el correo secundario y el teléfono")
    public UsuarioResponse guardarContacto(@PathVariable Long id, @RequestBody ContactoRequest datos) {
        return usuarioService.guardarContacto(id, datos);
    }

    @PutMapping(value = "/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Sube la foto de perfil al servidor y guarda solo su URL en la base")
    public UsuarioResponse guardarFoto(@PathVariable Long id, @RequestPart("archivo") MultipartFile archivo) {
        return usuarioService.guardarFoto(id, archivo);
    }

    @GetMapping("/fotos/{archivo}")
    @Operation(summary = "Entrega la imagen de la URL guardada en la cuenta")
    public ResponseEntity<byte[]> obtenerFoto(@PathVariable String archivo) {
        FotoArchivo foto = usuarioService.obtenerFoto(archivo);
        MediaType tipo = MediaTypeFactory.getMediaType(foto.ruta()).orElse(MediaType.IMAGE_JPEG);
        return ResponseEntity.ok().contentType(tipo).body(foto.contenido());
    }

    @PutMapping("/{id}/contrasena")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cambia la contraseña")
    public void cambiarContrasena(@PathVariable Long id, @RequestBody CambiarContrasenaRequest datos) {
        usuarioService.cambiarContrasena(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Elimina una cuenta de usuario final que no tenga cuotas por pagar")
    public void eliminar(@PathVariable Long id) {
        usuarioService.eliminar(id);
    }
}
