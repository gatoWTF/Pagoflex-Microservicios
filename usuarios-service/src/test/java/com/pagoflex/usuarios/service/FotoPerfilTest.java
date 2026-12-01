package com.pagoflex.usuarios.service;

import com.pagoflex.usuarios.client.CompromisoClient;
import com.pagoflex.usuarios.client.RolClient;
import com.pagoflex.usuarios.dto.FotoArchivo;
import com.pagoflex.usuarios.dto.UsuarioResponse;
import com.pagoflex.usuarios.model.RolId;
import com.pagoflex.usuarios.model.Usuario;
import com.pagoflex.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FotoPerfilTest {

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

    @TempDir
    Path carpetaTemporal;

    private Usuario camila(String foto) {
        return Usuario.builder().id(1L).nombre("Camila Rojas").rut("15.834.207-3")
                .correo("crojas@correo.ejemplo").contrasena("x").rolId(RolId.USUARIO_FINAL).foto(foto).build();
    }

    private MockMultipartFile imagen(String tipo, int bytes) {
        return new MockMultipartFile("archivo", "foto", tipo, new byte[bytes]);
    }

    private ResponseStatusException esperarError(Runnable accion) {
        return assertThrows(ResponseStatusException.class, accion::run);
    }

    @Test
    void guardarFoto_sinArchivo_lanzaError() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila(null)));

        ResponseStatusException error = esperarError(() -> usuarioService.guardarFoto(1L, imagen("image/jpeg", 0)));

        assertEquals("Elige una imagen", error.getReason());
    }

    @Test
    void guardarFoto_conTipoNoPermitido_lanzaError() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila(null)));

        ResponseStatusException error = esperarError(() -> usuarioService.guardarFoto(1L, imagen("application/pdf", 10)));

        assertEquals("La foto debe ser JPG o PNG", error.getReason());
    }

    @Test
    void guardarFoto_muyGrande_lanzaError() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila(null)));
        MockMultipartFile grande = imagen("image/jpeg", (int) UsuarioService.TAMANO_MAXIMO_FOTO + 1);

        ResponseStatusException error = esperarError(() -> usuarioService.guardarFoto(1L, grande));

        assertEquals("La foto no puede pesar más de 2 MB", error.getReason());
        verify(fotoAlmacen, never()).guardar(any(), any(), any());
    }

    @Test
    void guardarFoto_queNoSePuedeLeer_lanzaError() throws IOException {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila(null)));
        MultipartFile archivo = mock(MultipartFile.class);
        when(archivo.isEmpty()).thenReturn(false);
        when(archivo.getContentType()).thenReturn("image/jpeg");
        when(archivo.getSize()).thenReturn(10L);
        when(archivo.getBytes()).thenThrow(new IOException("roto"));

        ResponseStatusException error = esperarError(() -> usuarioService.guardarFoto(1L, archivo));

        assertEquals("No se pudo leer la imagen", error.getReason());
    }

    @Test
    void guardarFoto_jpg_guardaLaRutaEnLaCuenta() {
        Usuario cuenta = camila(null);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cuenta));
        when(fotoAlmacen.guardar(any(), any(), any())).thenReturn("fotos-perfil/usuario_1.jpg");
        when(usuarioRepository.save(cuenta)).thenReturn(cuenta);

        UsuarioResponse resultado = usuarioService.guardarFoto(1L, imagen("image/jpeg", 10));

        assertEquals("fotos-perfil/usuario_1.jpg", cuenta.getFoto());
        assertEquals("fotos-perfil/usuario_1.jpg", resultado.foto());
        verify(fotoAlmacen, never()).borrar(any());
    }

    @Test
    void guardarFoto_pngQueReemplazaUnJpg_borraElArchivoAnterior() {
        Usuario cuenta = camila("fotos-perfil/usuario_1.jpg");
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cuenta));
        when(fotoAlmacen.guardar(any(), any(), any())).thenReturn("fotos-perfil/usuario_1.png");
        when(usuarioRepository.save(cuenta)).thenReturn(cuenta);

        usuarioService.guardarFoto(1L, imagen("image/png", 10));

        verify(fotoAlmacen).borrar("fotos-perfil/usuario_1.jpg");
        assertEquals("fotos-perfil/usuario_1.png", cuenta.getFoto());
    }

    @Test
    void obtenerFoto_sinFoto_lanzaNoEncontrado() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila(null)));

        ResponseStatusException error = esperarError(() -> usuarioService.obtenerFoto(1L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void obtenerFoto_conArchivoPerdido_lanzaNoEncontrado() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila("fotos-perfil/usuario_1.jpg")));
        when(fotoAlmacen.leer("fotos-perfil/usuario_1.jpg")).thenReturn(null);

        ResponseStatusException error = esperarError(() -> usuarioService.obtenerFoto(1L));

        assertEquals("La cuenta no tiene foto", error.getReason());
    }

    @Test
    void obtenerFoto_conArchivo_devuelveSusBytes() {
        byte[] contenido = {1, 2, 3};
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(camila("fotos-perfil/usuario_1.jpg")));
        when(fotoAlmacen.leer("fotos-perfil/usuario_1.jpg")).thenReturn(contenido);

        FotoArchivo foto = usuarioService.obtenerFoto(1L);

        assertArrayEquals(contenido, foto.contenido());
        assertEquals("fotos-perfil/usuario_1.jpg", foto.ruta());
    }

    @Test
    void eliminarCuenta_conFoto_borraTambienElArchivo() {
        Usuario cuenta = camila("fotos-perfil/usuario_1.jpg");
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cuenta));
        when(compromisoClient.tieneCuotasPorPagar("15.834.207-3")).thenReturn(false);

        usuarioService.eliminar(1L);

        verify(fotoAlmacen).borrar("fotos-perfil/usuario_1.jpg");
    }

    @Test
    void almacen_guardaLeeYBorraEnDisco() {
        String carpeta = carpetaTemporal.resolve("fotos").toString();
        FotoAlmacen almacen = new FotoAlmacen(carpeta);

        String ruta = almacen.guardar(7L, new byte[]{4, 5}, "jpg");

        assertEquals(carpeta + "/usuario_7.jpg", ruta);
        assertArrayEquals(new byte[]{4, 5}, almacen.leer(ruta));
        almacen.borrar(ruta);
        assertFalse(Files.exists(Path.of(ruta)));
        assertNull(almacen.leer(ruta));
    }

    @Test
    void almacen_borrarSinRuta_noHaceNada() {
        FotoAlmacen almacen = new FotoAlmacen(carpetaTemporal.toString());

        almacen.borrar(null);

        assertTrue(Files.exists(carpetaTemporal));
    }

    @Test
    void almacen_conCarpetaQueEsUnArchivo_lanzaError() throws IOException {
        Path archivo = Files.createFile(carpetaTemporal.resolve("no-es-carpeta"));
        FotoAlmacen almacen = new FotoAlmacen(archivo.toString());

        ResponseStatusException error = esperarError(() -> almacen.guardar(7L, new byte[]{1}, "jpg"));

        assertEquals("No se pudo guardar la foto", error.getReason());
    }

    @Test
    void almacen_leerUnaCarpeta_devuelveNada() {
        FotoAlmacen almacen = new FotoAlmacen(carpetaTemporal.toString());

        assertNull(almacen.leer(carpetaTemporal.toString()));
    }

    @Test
    void almacen_borrarUnaCarpetaConArchivos_lanzaError() throws IOException {
        Files.createFile(carpetaTemporal.resolve("dentro.jpg"));
        FotoAlmacen almacen = new FotoAlmacen(carpetaTemporal.toString());

        ResponseStatusException error = esperarError(() -> almacen.borrar(carpetaTemporal.toString()));

        assertEquals("No se pudo borrar la foto", error.getReason());
    }
}
