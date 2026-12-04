package com.pagoflex.usuarios.service;

import com.pagoflex.usuarios.client.CompromisoClient;
import com.pagoflex.usuarios.client.RolClient;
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
import com.pagoflex.usuarios.dto.RolDto;
import com.pagoflex.usuarios.dto.TitularResponse;
import com.pagoflex.usuarios.dto.UsuarioResponse;
import com.pagoflex.usuarios.model.RolId;
import com.pagoflex.usuarios.model.Rut;
import com.pagoflex.usuarios.model.Usuario;
import com.pagoflex.usuarios.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private static final int LARGO_MINIMO_CONTRASENA = 6;
    private static final Pattern PATRON_CORREO =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");

    static final int MINUTOS_CODIGO = 10;
    static final int INTENTOS_MAXIMOS = 5;
    static final long TAMANO_MAXIMO_FOTO = 2L * 1024 * 1024;
    static final String URL_FOTOS = "/api/usuarios/fotos/";
    static final String MENSAJE_RECUPERACION = "Si el correo está registrado, te enviamos un código de verificación";

    private final UsuarioRepository usuarioRepository;
    private final RolClient rolClient;
    private final CompromisoClient compromisoClient;
    private final PasswordEncoder passwordEncoder;
    private final FotoAlmacen fotoAlmacen;
    private final SecureRandom azar = new SecureRandom();

    public UsuarioResponse obtener(Long id) {
        return aRespuesta(buscar(id));
    }

    public TitularResponse buscarTitular(String rut) {
        if (vacio(rut)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica el RUT");
        }
        return buscarPorRut(rut)
                .map(usuario -> new TitularResponse(usuario.getRut(), usuario.getNombre()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay una cuenta con este RUT"));
    }

    public UsuarioResponse registrar(RegistroRequest datos) {
        validarCuentaNueva(datos.nombre(), datos.rut(), datos.correo(), datos.contrasena());
        validarRol(RolId.USUARIO_FINAL);
        return aRespuesta(usuarioRepository.save(nuevaCuenta(
                datos.nombre(), datos.rut(), datos.correo(), datos.contrasena(), RolId.USUARIO_FINAL, null)));
    }

    public UsuarioResponse crearCuentaInterna(CuentaInternaRequest datos) {
        validarAdministrador(datos.adminId());
        if (!RolId.EJECUTIVO.equals(datos.rolId()) && !RolId.AGENTE.equals(datos.rolId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solo se pueden crear cuentas de ejecutivo o de agente");
        }
        String empresa = null;
        if (RolId.EJECUTIVO.equals(datos.rolId())) {
            if (vacio(datos.empresaCodigo())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige la empresa del ejecutivo");
            }
            empresa = datos.empresaCodigo().trim().toUpperCase();
        }
        validarCuentaNueva(datos.nombre(), datos.rut(), datos.correo(), datos.contrasena());
        validarRol(datos.rolId());
        return aRespuesta(usuarioRepository.save(nuevaCuenta(
                datos.nombre(), datos.rut(), datos.correo(), datos.contrasena(), datos.rolId(), empresa)));
    }

    public List<UsuarioResponse> listarCuentasInternas(Long adminId) {
        validarAdministrador(adminId);
        Map<Long, String> nombresDeRol = new HashMap<>();
        return usuarioRepository.findByRolIdInOrderByNombreAsc(List.of(RolId.EJECUTIVO, RolId.AGENTE)).stream()
                .map(usuario -> aRespuesta(usuario,
                        nombresDeRol.computeIfAbsent(usuario.getRolId(), this::nombreDelRol)))
                .toList();
    }

    public UsuarioResponse iniciarSesion(LoginRequest datos) {
        if (vacio(datos.correo()) || vacio(datos.contrasena())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu correo y tu contraseña");
        }
        Usuario usuario = usuarioRepository.findByCorreo(limpiarCorreo(datos.correo()))
                .filter(u -> passwordEncoder.matches(datos.contrasena(), u.getContrasena()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Correo y/o contraseña incorrectos"));
        return aRespuesta(usuario);
    }

    public UsuarioResponse actualizar(Long id, ActualizarUsuarioRequest datos) {
        Usuario usuario = buscar(id);

        if (vacio(datos.nombre()) || vacio(datos.rut()) || vacio(datos.correo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nombre, RUT y correo son obligatorios");
        }
        validarNombreYCorreo(datos.nombre(), datos.correo());
        if (!Rut.clave(datos.rut()).equals(Rut.clave(usuario.getRut()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El RUT no se puede cambiar");
        }
        String correo = limpiarCorreo(datos.correo());
        if (usuarioRepository.existsByCorreoAndIdNot(correo, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con este correo");
        }

        usuario.setNombre(datos.nombre().trim());
        usuario.setCorreo(correo);
        Usuario guardado = usuarioRepository.save(usuario);
        compromisoClient.actualizarNombreTitular(guardado.getRut(), guardado.getNombre());
        return aRespuesta(guardado);
    }

    public UsuarioResponse guardarContacto(Long id, ContactoRequest datos) {
        Usuario usuario = buscar(id);
        String correo2 = datos == null || vacio(datos.correoSecundario()) ? null : limpiarCorreo(datos.correoSecundario());
        String telefono = datos == null || vacio(datos.telefono()) ? null : datos.telefono().trim();

        if (correo2 != null && !PATRON_CORREO.matcher(correo2).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correo secundario no válido");
        }
        if (telefono != null && !telefonoValido(telefono)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Teléfono no válido");
        }

        usuario.setCorreoSecundario(correo2);
        usuario.setTelefono(telefono);
        return aRespuesta(usuarioRepository.save(usuario));
    }

    public UsuarioResponse guardarFoto(Long id, MultipartFile archivo) {
        Usuario usuario = buscar(id);
        if (archivo == null || archivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Elige una imagen");
        }
        String tipo = archivo.getContentType();
        if (!"image/jpeg".equals(tipo) && !"image/png".equals(tipo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La foto debe ser JPG o PNG");
        }
        if (archivo.getSize() > TAMANO_MAXIMO_FOTO) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La foto no puede pesar más de 2 MB");
        }

        String extension = "image/png".equals(tipo) ? "png" : "jpg";
        String nombre = fotoAlmacen.guardar(usuario.getId(), leerBytes(archivo), extension);
        String url = URL_FOTOS + nombre;
        if (usuario.getFoto() != null && !usuario.getFoto().equals(url)) {
            fotoAlmacen.borrar(nombreDelArchivo(usuario.getFoto()));
        }
        usuario.setFoto(url);
        return aRespuesta(usuarioRepository.save(usuario));
    }

    public FotoArchivo obtenerFoto(String nombre) {
        byte[] contenido = fotoAlmacen.leer(nombre);
        if (contenido == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La foto no existe");
        }
        return new FotoArchivo(contenido, nombre);
    }

    private String nombreDelArchivo(String url) {
        return url == null ? null : url.substring(url.lastIndexOf('/') + 1);
    }

    public void cambiarContrasena(Long id, CambiarContrasenaRequest datos) {
        Usuario usuario = buscar(id);

        if (vacio(datos.actual()) || !passwordEncoder.matches(datos.actual(), usuario.getContrasena())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "La contraseña actual es incorrecta");
        }
        validarContrasena(datos.nueva());
        if (passwordEncoder.matches(datos.nueva(), usuario.getContrasena())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña debe ser distinta a la actual");
        }

        usuario.setContrasena(passwordEncoder.encode(datos.nueva()));
        usuarioRepository.save(usuario);
    }

    public RecuperacionResponse solicitarRecuperacion(RecuperacionRequest datos) {
        if (datos == null || vacio(datos.correo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu correo");
        }
        Optional<Usuario> cuenta = usuarioRepository.findByCorreo(limpiarCorreo(datos.correo()));
        if (cuenta.isEmpty()) {
            return new RecuperacionResponse(MENSAJE_RECUPERACION, null, MINUTOS_CODIGO);
        }

        String codigo = String.format("%06d", azar.nextInt(1_000_000));
        Usuario usuario = cuenta.get();
        usuario.setCodigoRecuperacion(passwordEncoder.encode(codigo));
        usuario.setCodigoVence(LocalDateTime.now().plusMinutes(MINUTOS_CODIGO));
        usuario.setIntentosRecuperacion(0);
        usuarioRepository.save(usuario);
        return new RecuperacionResponse(MENSAJE_RECUPERACION, codigo, MINUTOS_CODIGO);
    }

    public void confirmarRecuperacion(ConfirmarRecuperacionRequest datos) {
        if (datos == null || vacio(datos.correo()) || vacio(datos.codigo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresa tu correo y el código");
        }
        Usuario usuario = usuarioRepository.findByCorreo(limpiarCorreo(datos.correo()))
                .filter(u -> u.getCodigoRecuperacion() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código no es válido"));

        if (usuario.getCodigoVence() == null || usuario.getCodigoVence().isBefore(LocalDateTime.now())) {
            borrarCodigo(usuario);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código venció. Pide uno nuevo");
        }
        if (!passwordEncoder.matches(datos.codigo().trim(), usuario.getCodigoRecuperacion())) {
            int intentos = (usuario.getIntentosRecuperacion() == null ? 0 : usuario.getIntentosRecuperacion()) + 1;
            if (intentos >= INTENTOS_MAXIMOS) {
                borrarCodigo(usuario);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Demasiados intentos. Pide un código nuevo");
            }
            usuario.setIntentosRecuperacion(intentos);
            usuarioRepository.save(usuario);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El código no es válido");
        }
        validarContrasena(datos.nueva());

        usuario.setContrasena(passwordEncoder.encode(datos.nueva()));
        borrarCodigo(usuario);
    }

    public void eliminar(Long id) {
        Usuario usuario = buscar(id);

        if (!RolId.USUARIO_FINAL.equals(usuario.getRolId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo las cuentas de usuario final se pueden eliminar");
        }
        if (compromisoClient.tieneCuotasPorPagar(usuario.getRut())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes eliminar tu cuenta mientras tengas cuotas por pagar");
        }

        usuarioRepository.delete(usuario);
        fotoAlmacen.borrar(nombreDelArchivo(usuario.getFoto()));
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }

    private void validarAdministrador(Long adminId) {
        boolean esAdministrador = adminId != null && usuarioRepository.findById(adminId)
                .map(usuario -> RolId.ADMINISTRADOR.equals(usuario.getRolId()))
                .orElse(false);
        if (!esAdministrador) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador puede gestionar cuentas internas");
        }
    }

    private void validarCuentaNueva(String nombre, String rut, String correo, String contrasena) {
        if (vacio(nombre) || vacio(rut) || vacio(correo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nombre, RUT y correo son obligatorios");
        }
        validarNombreYCorreo(nombre, correo);
        if (!Rut.valido(rut)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RUT no válido");
        }
        validarContrasena(contrasena);
        if (usuarioRepository.existsByCorreo(limpiarCorreo(correo))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con este correo");
        }
        if (buscarPorRut(rut).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una cuenta con este RUT");
        }
    }

    private Usuario nuevaCuenta(String nombre, String rut, String correo, String contrasena, Long rolId, String empresa) {
        return Usuario.builder()
                .nombre(nombre.trim())
                .rut(rut.trim().toUpperCase())
                .correo(limpiarCorreo(correo))
                .contrasena(passwordEncoder.encode(contrasena))
                .rolId(rolId)
                .empresaCodigo(empresa)
                .build();
    }

    private void borrarCodigo(Usuario usuario) {
        usuario.setCodigoRecuperacion(null);
        usuario.setCodigoVence(null);
        usuario.setIntentosRecuperacion(null);
        usuarioRepository.save(usuario);
    }

    private byte[] leerBytes(MultipartFile archivo) {
        try {
            return archivo.getBytes();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer la imagen");
        }
    }

    private void validarNombreYCorreo(String nombre, String correo) {
        if (!nombre.trim().chars().allMatch(c -> Character.isLetter(c) || Character.isWhitespace(c))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre no puede llevar números");
        }
        if (!PATRON_CORREO.matcher(limpiarCorreo(correo)).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correo no válido");
        }
    }

    private void validarContrasena(String contrasena) {
        boolean valida = contrasena != null
                && contrasena.length() >= LARGO_MINIMO_CONTRASENA
                && contrasena.chars().anyMatch(Character::isUpperCase)
                && contrasena.chars().anyMatch(Character::isLowerCase)
                && contrasena.chars().anyMatch(Character::isDigit);
        if (!valida) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos " + LARGO_MINIMO_CONTRASENA
                            + " caracteres, una mayúscula, una minúscula y un número");
        }
    }

    private void validarRol(Long rolId) {
        if (rolClient.obtener(rolId) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol indicado no existe");
        }
    }

    private String nombreDelRol(Long rolId) {
        RolDto rol = rolClient.obtener(rolId);
        return rol != null ? rol.nombre() : "";
    }

    private UsuarioResponse aRespuesta(Usuario usuario) {
        return aRespuesta(usuario, nombreDelRol(usuario.getRolId()));
    }

    private UsuarioResponse aRespuesta(Usuario usuario, String nombreRol) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getNombre(),
                usuario.getRut(),
                usuario.getCorreo(),
                usuario.getRolId(),
                nombreRol,
                usuario.getCorreoSecundario(),
                usuario.getTelefono(),
                usuario.getEmpresaCodigo(),
                usuario.getFoto()
        );
    }

    private boolean telefonoValido(String telefono) {
        long digitos = telefono.chars().filter(Character::isDigit).count();
        return telefono.matches("[0-9+\\s-]+") && digitos >= 8 && digitos <= 15;
    }

    private String limpiarCorreo(String correo) {
        return correo.trim().toLowerCase();
    }

    private Optional<Usuario> buscarPorRut(String rut) {
        String buscado = Rut.clave(rut);
        return usuarioRepository.findAll().stream()
                .filter(usuario -> Rut.clave(usuario.getRut()).equals(buscado))
                .findFirst();
    }

    private boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
