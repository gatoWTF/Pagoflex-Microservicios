package com.pagoflex.usuarios.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class FotoAlmacen {

    private final String carpeta;

    public FotoAlmacen(@Value("${fotos.carpeta:fotos-perfil}") String carpeta) {
        this.carpeta = carpeta;
    }

    public String guardar(Long idUsuario, byte[] contenido, String extension) {
        String ruta = carpeta + "/usuario_" + idUsuario + "." + extension;
        try {
            Files.createDirectories(Path.of(carpeta));
            Files.write(Path.of(ruta), contenido);
            return ruta;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo guardar la foto");
        }
    }

    public byte[] leer(String ruta) {
        Path archivo = Path.of(ruta);
        if (!Files.isRegularFile(archivo)) {
            return null;
        }
        try {
            return Files.readAllBytes(archivo);
        } catch (IOException e) {
            return null;
        }
    }

    public void borrar(String ruta) {
        if (ruta == null) {
            return;
        }
        try {
            Files.deleteIfExists(Path.of(ruta));
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo borrar la foto");
        }
    }
}
