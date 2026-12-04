package com.pagoflex.usuarios.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

@Component
public class FotoAlmacen {

    private static final Pattern NOMBRE_VALIDO = Pattern.compile("usuario_\\d+\\.(jpg|png)");

    private final String carpeta;

    public FotoAlmacen(@Value("${fotos.carpeta:fotos-perfil}") String carpeta) {
        this.carpeta = carpeta;
    }

    public String guardar(Long idUsuario, byte[] contenido, String extension) {
        String nombre = "usuario_" + idUsuario + "." + extension;
        try {
            Files.createDirectories(Path.of(carpeta));
            Files.write(Path.of(carpeta, nombre), contenido);
            return nombre;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo guardar la foto");
        }
    }

    public byte[] leer(String nombre) {
        if (!nombreValido(nombre)) {
            return null;
        }
        Path archivo = Path.of(carpeta, nombre);
        if (!Files.isRegularFile(archivo)) {
            return null;
        }
        try {
            return Files.readAllBytes(archivo);
        } catch (IOException e) {
            return null;
        }
    }

    public void borrar(String nombre) {
        if (!nombreValido(nombre)) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(carpeta, nombre));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo borrar la foto");
        }
    }

    private boolean nombreValido(String nombre) {
        return nombre != null && NOMBRE_VALIDO.matcher(nombre).matches();
    }
}
