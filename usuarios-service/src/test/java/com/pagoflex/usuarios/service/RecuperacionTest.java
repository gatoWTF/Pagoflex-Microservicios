package com.pagoflex.usuarios.service;

import com.pagoflex.usuarios.client.CompromisoClient;
import com.pagoflex.usuarios.client.RolClient;
import com.pagoflex.usuarios.dto.ConfirmarRecuperacionRequest;
import com.pagoflex.usuarios.dto.RecuperacionRequest;
import com.pagoflex.usuarios.dto.RecuperacionResponse;
import com.pagoflex.usuarios.model.RolId;
import com.pagoflex.usuarios.model.Usuario;
import com.pagoflex.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecuperacionTest {

    private static final String CORREO = "crojas@correo.ejemplo";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private RolClient rolClient;

    @Mock
    private CompromisoClient compromisoClient;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private FotoAlmacen fotoAlmacen;

    @InjectMocks
    private UsuarioService usuarioService;

    private Usuario camila(LocalDateTime vence, Integer intentos) {
        return Usuario.builder().id(1L).nombre("Camila Rojas").rut("15.834.207-3").correo(CORREO)
                .contrasena("clave-vieja").rolId(RolId.USUARIO_FINAL)
                .codigoRecuperacion("codigo-encriptado").codigoVence(vence).intentosRecuperacion(intentos).build();
    }

    private ResponseStatusException esperarError(Runnable accion) {
        return assertThrows(ResponseStatusException.class, accion::run);
    }

    @Test
    void solicitar_sinCorreo_lanzaError() {
        ResponseStatusException error = esperarError(() -> usuarioService.solicitarRecuperacion(new RecuperacionRequest(" ")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals("Ingresa tu correo", error.getReason());
    }

    @Test
    void solicitar_conCorreoNoRegistrado_respondeElMismoMensajeSinCodigo() {
        when(usuarioRepository.findByCorreo("nadie@correo.ejemplo")).thenReturn(Optional.empty());

        RecuperacionResponse respuesta = usuarioService.solicitarRecuperacion(new RecuperacionRequest("Nadie@correo.ejemplo"));

        assertEquals(UsuarioService.MENSAJE_RECUPERACION, respuesta.mensaje());
        assertNull(respuesta.codigo());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void solicitar_conCorreoRegistrado_guardaElCodigoEncriptadoConVencimiento() {
        Usuario cuenta = camila(null, null);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));
        ArgumentCaptor<String> codigoEncriptado = ArgumentCaptor.forClass(String.class);
        when(passwordEncoder.encode(codigoEncriptado.capture())).thenReturn("hash-del-codigo");

        RecuperacionResponse respuesta = usuarioService.solicitarRecuperacion(new RecuperacionRequest(CORREO));

        assertTrue(respuesta.codigo().matches("\\d{6}"));
        assertEquals(respuesta.codigo(), codigoEncriptado.getValue());
        assertEquals("hash-del-codigo", cuenta.getCodigoRecuperacion());
        assertTrue(cuenta.getCodigoVence().isAfter(LocalDateTime.now().plusMinutes(9)));
        assertEquals(0, cuenta.getIntentosRecuperacion());
        verify(usuarioRepository).save(cuenta);
    }

    @Test
    void confirmar_sinCodigo_lanzaError() {
        ResponseStatusException error = esperarError(() -> usuarioService.confirmarRecuperacion(
                new ConfirmarRecuperacionRequest(CORREO, "", "Nueva2026")));

        assertEquals("Ingresa tu correo y el código", error.getReason());
    }

    @Test
    void confirmar_sinCodigoPedido_lanzaCodigoNoValido() {
        Usuario cuenta = camila(null, null);
        cuenta.setCodigoRecuperacion(null);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));

        ResponseStatusException error = esperarError(() -> usuarioService.confirmarRecuperacion(
                new ConfirmarRecuperacionRequest(CORREO, "123456", "Nueva2026")));

        assertEquals("El código no es válido", error.getReason());
    }

    @Test
    void confirmar_conCodigoVencido_loBorraYAvisa() {
        Usuario cuenta = camila(LocalDateTime.now().minusMinutes(1), 0);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));

        ResponseStatusException error = esperarError(() -> usuarioService.confirmarRecuperacion(
                new ConfirmarRecuperacionRequest(CORREO, "123456", "Nueva2026")));

        assertEquals("El código venció. Pide uno nuevo", error.getReason());
        assertNull(cuenta.getCodigoRecuperacion());
        assertEquals("clave-vieja", cuenta.getContrasena());
    }

    @Test
    void confirmar_conCodigoIncorrecto_sumaUnIntento() {
        Usuario cuenta = camila(LocalDateTime.now().plusMinutes(5), null);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));
        when(passwordEncoder.matches("000000", "codigo-encriptado")).thenReturn(false);

        ResponseStatusException error = esperarError(() -> usuarioService.confirmarRecuperacion(
                new ConfirmarRecuperacionRequest(CORREO, "000000", "Nueva2026")));

        assertEquals("El código no es válido", error.getReason());
        assertEquals(1, cuenta.getIntentosRecuperacion());
        assertEquals("codigo-encriptado", cuenta.getCodigoRecuperacion());
    }

    @Test
    void confirmar_quintoIntentoIncorrecto_borraElCodigo() {
        Usuario cuenta = camila(LocalDateTime.now().plusMinutes(5), UsuarioService.INTENTOS_MAXIMOS - 1);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));
        when(passwordEncoder.matches("000000", "codigo-encriptado")).thenReturn(false);

        ResponseStatusException error = esperarError(() -> usuarioService.confirmarRecuperacion(
                new ConfirmarRecuperacionRequest(CORREO, "000000", "Nueva2026")));

        assertEquals("Demasiados intentos. Pide un código nuevo", error.getReason());
        assertNull(cuenta.getCodigoRecuperacion());
    }

    @Test
    void confirmar_conContrasenaDebil_noGastaElCodigo() {
        Usuario cuenta = camila(LocalDateTime.now().plusMinutes(5), 0);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));
        when(passwordEncoder.matches("123456", "codigo-encriptado")).thenReturn(true);

        ResponseStatusException error = esperarError(() -> usuarioService.confirmarRecuperacion(
                new ConfirmarRecuperacionRequest(CORREO, "123456", "corta")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals("codigo-encriptado", cuenta.getCodigoRecuperacion());
        assertEquals("clave-vieja", cuenta.getContrasena());
    }

    @Test
    void confirmar_conCodigoCorrecto_cambiaLaClaveYBorraElCodigo() {
        Usuario cuenta = camila(LocalDateTime.now().plusMinutes(5), 2);
        when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(cuenta));
        when(passwordEncoder.matches("123456", "codigo-encriptado")).thenReturn(true);
        when(passwordEncoder.encode("Nueva2026")).thenReturn("clave-nueva");

        usuarioService.confirmarRecuperacion(new ConfirmarRecuperacionRequest(CORREO, " 123456 ", "Nueva2026"));

        assertEquals("clave-nueva", cuenta.getContrasena());
        assertNull(cuenta.getCodigoRecuperacion());
        assertNull(cuenta.getCodigoVence());
        assertNull(cuenta.getIntentosRecuperacion());
        verify(usuarioRepository).save(cuenta);
    }
}
