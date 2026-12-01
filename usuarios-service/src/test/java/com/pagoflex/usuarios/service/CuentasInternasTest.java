package com.pagoflex.usuarios.service;

import com.pagoflex.usuarios.client.CompromisoClient;
import com.pagoflex.usuarios.client.RolClient;
import com.pagoflex.usuarios.dto.CuentaInternaRequest;
import com.pagoflex.usuarios.dto.RolDto;
import com.pagoflex.usuarios.dto.UsuarioResponse;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CuentasInternasTest {

    private static final Long ID_ADMIN = 21L;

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

    private Usuario cuenta(Long id, String nombre, Long rolId) {
        return Usuario.builder().id(id).nombre(nombre).rut("20.531.784-8")
                .correo("admin@pagoflex.ejemplo").contrasena("x").rolId(rolId).build();
    }

    private void hayAdministrador() {
        when(usuarioRepository.findById(ID_ADMIN)).thenReturn(Optional.of(cuenta(ID_ADMIN, "Ignacio Rivas", RolId.ADMINISTRADOR)));
    }

    private CuentaInternaRequest ejecutivo(String empresa) {
        return new CuentaInternaRequest(ID_ADMIN, "Paula Saavedra", "14.629.853-2",
                "psaavedra@altosmaipo.ejemplo", RolId.EJECUTIVO, empresa, "Pagoflex1");
    }

    private ResponseStatusException esperarError(Runnable accion) {
        return assertThrows(ResponseStatusException.class, accion::run);
    }

    @Test
    void crearCuentaInterna_sinAdministrador_lanzaProhibido() {
        CuentaInternaRequest datos = new CuentaInternaRequest(null, "Paula Saavedra", "14.629.853-2",
                "psaavedra@altosmaipo.ejemplo", RolId.EJECUTIVO, "EC-01", "Pagoflex1");

        ResponseStatusException error = esperarError(() -> usuarioService.crearCuentaInterna(datos));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void crearCuentaInterna_pedidaPorUnAgente_lanzaProhibido() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(cuenta(5L, "Daniela Ortiz", RolId.AGENTE)));
        CuentaInternaRequest datos = new CuentaInternaRequest(5L, "Paula Saavedra", "14.629.853-2",
                "psaavedra@altosmaipo.ejemplo", RolId.AGENTE, null, "Pagoflex1");

        ResponseStatusException error = esperarError(() -> usuarioService.crearCuentaInterna(datos));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        assertEquals("Solo un administrador puede gestionar cuentas internas", error.getReason());
    }

    @Test
    void crearCuentaInterna_conRolUsuarioFinal_lanzaError() {
        hayAdministrador();
        CuentaInternaRequest datos = new CuentaInternaRequest(ID_ADMIN, "Camila Rojas", "15.834.207-3",
                "crojas@correo.ejemplo", RolId.USUARIO_FINAL, null, "Pagoflex1");

        ResponseStatusException error = esperarError(() -> usuarioService.crearCuentaInterna(datos));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals("Solo se pueden crear cuentas de ejecutivo o de agente", error.getReason());
    }

    @Test
    void crearCuentaInterna_ejecutivoSinEmpresa_lanzaError() {
        hayAdministrador();

        ResponseStatusException error = esperarError(() -> usuarioService.crearCuentaInterna(ejecutivo(" ")));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals("Elige la empresa del ejecutivo", error.getReason());
    }

    @Test
    void crearCuentaInterna_conCorreoRepetido_lanzaConflicto() {
        hayAdministrador();
        when(usuarioRepository.existsByCorreo("psaavedra@altosmaipo.ejemplo")).thenReturn(true);

        ResponseStatusException error = esperarError(() -> usuarioService.crearCuentaInterna(ejecutivo("EC-01")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void crearCuentaInterna_ejecutivoValido_guardaConSuEmpresaYClaveEncriptada() {
        hayAdministrador();
        when(rolClient.obtener(RolId.EJECUTIVO)).thenReturn(new RolDto(RolId.EJECUTIVO, "Ejecutivo de empresa"));
        when(passwordEncoder.encode("Pagoflex1")).thenReturn("encriptada");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);

        UsuarioResponse resultado = usuarioService.crearCuentaInterna(ejecutivo("ec-01"));

        verify(usuarioRepository).save(guardado.capture());
        assertEquals(RolId.EJECUTIVO, guardado.getValue().getRolId());
        assertEquals("EC-01", guardado.getValue().getEmpresaCodigo());
        assertEquals("encriptada", guardado.getValue().getContrasena());
        assertEquals("EC-01", resultado.empresaCodigo());
        assertEquals("Ejecutivo de empresa", resultado.rolNombre());
    }

    @Test
    void crearCuentaInterna_agente_guardaSinEmpresa() {
        hayAdministrador();
        when(rolClient.obtener(RolId.AGENTE)).thenReturn(new RolDto(RolId.AGENTE, "Agente PagoFlex"));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        CuentaInternaRequest datos = new CuentaInternaRequest(ID_ADMIN, "Daniela Ortiz", "18.352.091-1",
                "dortiz2@pagoflex.ejemplo", RolId.AGENTE, "EC-01", "Pagoflex1");

        UsuarioResponse resultado = usuarioService.crearCuentaInterna(datos);

        assertEquals(RolId.AGENTE, resultado.rolId());
        assertNull(resultado.empresaCodigo());
    }

    @Test
    void listarCuentasInternas_sinAdministrador_lanzaProhibido() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = esperarError(() -> usuarioService.listarCuentasInternas(99L));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
    }

    @Test
    void listarCuentasInternas_conAdministrador_devuelveEjecutivosYAgentesConsultandoCadaRolUnaVez() {
        hayAdministrador();
        when(usuarioRepository.findByRolIdInOrderByNombreAsc(List.of(RolId.EJECUTIVO, RolId.AGENTE))).thenReturn(List.of(
                cuenta(9L, "Claudia Henríquez", RolId.EJECUTIVO),
                cuenta(10L, "Daniela Ortiz", RolId.AGENTE),
                cuenta(11L, "Felipe Morales", RolId.EJECUTIVO)
        ));
        when(rolClient.obtener(RolId.EJECUTIVO)).thenReturn(new RolDto(RolId.EJECUTIVO, "Ejecutivo de empresa"));
        when(rolClient.obtener(RolId.AGENTE)).thenReturn(new RolDto(RolId.AGENTE, "Agente PagoFlex"));

        List<UsuarioResponse> resultado = usuarioService.listarCuentasInternas(ID_ADMIN);

        assertEquals(3, resultado.size());
        assertEquals("Agente PagoFlex", resultado.get(1).rolNombre());
        verify(rolClient, times(1)).obtener(RolId.EJECUTIVO);
    }
}
