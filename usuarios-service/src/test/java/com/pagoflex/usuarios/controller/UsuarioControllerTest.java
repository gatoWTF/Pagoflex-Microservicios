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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerTest {

    @Mock
    private UsuarioService usuarioService;

    @InjectMocks
    private UsuarioController usuarioController;

    private final UsuarioResponse camila = new UsuarioResponse(1L, "Camila Rojas", "15.834.207-3",
            "crojas@correo.ejemplo", 1L, "Usuario final", null, null, null, null);

    @Test
    void obtener_devuelveLaCuentaDelServicio() {
        when(usuarioService.obtener(1L)).thenReturn(camila);

        assertEquals(camila, usuarioController.obtener(1L));
    }

    @Test
    void buscarTitular_devuelveElTitularDelServicio() {
        TitularResponse titular = new TitularResponse("15.834.207-3", "Camila Rojas");
        when(usuarioService.buscarTitular("15.834.207-3")).thenReturn(titular);

        assertEquals(titular, usuarioController.buscarTitular("15.834.207-3"));
    }

    @Test
    void registrar_entregaLosDatosAlServicio() {
        RegistroRequest datos = new RegistroRequest("Camila Rojas", "15.834.207-3", "crojas@correo.ejemplo", "Pagoflex1");
        when(usuarioService.registrar(datos)).thenReturn(camila);

        assertEquals(camila, usuarioController.registrar(datos));
    }

    @Test
    void iniciarSesion_entregaLosDatosAlServicio() {
        LoginRequest datos = new LoginRequest("crojas@correo.ejemplo", "Pagoflex1");
        when(usuarioService.iniciarSesion(datos)).thenReturn(camila);

        assertEquals(camila, usuarioController.iniciarSesion(datos));
    }

    @Test
    void actualizar_entregaLosDatosAlServicio() {
        ActualizarUsuarioRequest datos = new ActualizarUsuarioRequest("Camila Rojas", "15.834.207-3", "crojas@correo.ejemplo");
        when(usuarioService.actualizar(1L, datos)).thenReturn(camila);

        assertEquals(camila, usuarioController.actualizar(1L, datos));
    }

    @Test
    void guardarContacto_entregaLosDatosAlServicio() {
        ContactoRequest datos = new ContactoRequest("camila@gmail.com", "+56912345678");
        when(usuarioService.guardarContacto(1L, datos)).thenReturn(camila);

        assertEquals(camila, usuarioController.guardarContacto(1L, datos));
    }

    @Test
    void cambiarContrasena_llamaAlServicio() {
        CambiarContrasenaRequest datos = new CambiarContrasenaRequest("Pagoflex1", "Nueva2026");

        usuarioController.cambiarContrasena(1L, datos);

        verify(usuarioService).cambiarContrasena(1L, datos);
    }

    @Test
    void eliminar_llamaAlServicio() {
        usuarioController.eliminar(1L);

        verify(usuarioService).eliminar(1L);
    }

    @Test
    void crearCuentaInterna_entregaLosDatosAlServicio() {
        CuentaInternaRequest datos = new CuentaInternaRequest(21L, "Paula Saavedra", "14.629.853-2",
                "psaavedra@altosmaipo.ejemplo", 2L, "EC-01", "Pagoflex1");
        when(usuarioService.crearCuentaInterna(datos)).thenReturn(camila);

        assertEquals(camila, usuarioController.crearCuentaInterna(datos));
    }

    @Test
    void listarCuentasInternas_devuelveLaListaDelServicio() {
        when(usuarioService.listarCuentasInternas(21L)).thenReturn(List.of(camila));

        assertEquals(List.of(camila), usuarioController.listarCuentasInternas(21L));
    }

    @Test
    void solicitarRecuperacion_devuelveLaRespuestaDelServicio() {
        RecuperacionRequest datos = new RecuperacionRequest("crojas@correo.ejemplo");
        RecuperacionResponse respuesta = new RecuperacionResponse("Enviado", "123456", 10);
        when(usuarioService.solicitarRecuperacion(datos)).thenReturn(respuesta);

        assertEquals(respuesta, usuarioController.solicitarRecuperacion(datos));
    }

    @Test
    void confirmarRecuperacion_llamaAlServicio() {
        ConfirmarRecuperacionRequest datos = new ConfirmarRecuperacionRequest("crojas@correo.ejemplo", "123456", "Nueva2026");

        usuarioController.confirmarRecuperacion(datos);

        verify(usuarioService).confirmarRecuperacion(datos);
    }

    @Test
    void guardarFoto_entregaElArchivoAlServicio() {
        MockMultipartFile archivo = new MockMultipartFile("archivo", "foto.jpg", "image/jpeg", new byte[]{1, 2});
        when(usuarioService.guardarFoto(1L, archivo)).thenReturn(camila);

        assertEquals(camila, usuarioController.guardarFoto(1L, archivo));
    }

    @Test
    void obtenerFoto_jpg_respondeLaImagenComoJpeg() {
        byte[] contenido = {1, 2, 3};
        when(usuarioService.obtenerFoto("usuario_1.jpg")).thenReturn(new FotoArchivo(contenido, "usuario_1.jpg"));

        ResponseEntity<byte[]> respuesta = usuarioController.obtenerFoto("usuario_1.jpg");

        assertEquals(MediaType.IMAGE_JPEG, respuesta.getHeaders().getContentType());
        assertArrayEquals(contenido, respuesta.getBody());
    }

    @Test
    void obtenerFoto_png_respondeLaImagenComoPng() {
        when(usuarioService.obtenerFoto("usuario_1.png")).thenReturn(new FotoArchivo(new byte[]{9}, "usuario_1.png"));

        ResponseEntity<byte[]> respuesta = usuarioController.obtenerFoto("usuario_1.png");

        assertEquals(MediaType.IMAGE_PNG, respuesta.getHeaders().getContentType());
    }
}
