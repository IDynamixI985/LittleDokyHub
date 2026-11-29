package com.littledokyhub.service;

import com.littledokyhub.model.Usuario;
import com.littledokyhub.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return usuarioRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> buscarPorId(Integer id) {
        return usuarioRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public Optional<Usuario> buscarPorEmail(String email) {
        return usuarioRepository.findByEmail(email);
    }

    public boolean guardar(Usuario datos) {
        if (datos.getId() == null) {
            if (usuarioRepository.existsByEmail(datos.getEmail())) {
                return false;
            }
            datos.setPassword(passwordEncoder.encode(datos.getPassword()));
            if (datos.getActivo() == null) {
                datos.setActivo(true);
            }
            usuarioRepository.save(datos);
            return true;
        }

        Optional<Usuario> existente = usuarioRepository.findById(datos.getId());
        if (existente.isEmpty()) {
            return false;
        }

        Usuario u = existente.get();
        u.setNombre(datos.getNombre());
        u.setEmail(datos.getEmail());
        if (datos.getPassword() != null && !datos.getPassword().isBlank()) {
            u.setPassword(passwordEncoder.encode(datos.getPassword()));
        }
        u.setTelefono(datos.getTelefono());
        u.setRol(datos.getRol());
        u.setActivo(datos.getActivo());
        usuarioRepository.save(u);
        return true;
    }

    public void guardarComoAdministrador(Usuario datos, String correoAdministrador) {
        // Serializa los cambios de permisos y comprueba que el actor conserve acceso.
        Usuario administrador = usuarioRepository.bloquearAdministradoresActivos().stream()
                .filter(usuario -> usuario.getEmail().equals(correoAdministrador))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Tu cuenta ya no tiene permisos de administración."));
        if (administrador.getId().equals(datos.getId())
                && (!Boolean.TRUE.equals(datos.getActivo()) || !"ADMIN".equals(datos.getRol().getNombre())
                        || !administrador.getEmail().equals(datos.getEmail()))) {
            throw new IllegalArgumentException("Conserva el correo, el rol y el estado activo de tu propia cuenta.");
        }
        if (usuarioRepository.findByEmail(datos.getEmail())
                .filter(usuario -> !usuario.getId().equals(datos.getId())).isPresent()) {
            throw new IllegalArgumentException("Ya existe un usuario con ese correo.");
        }
        if (!guardar(datos)) {
            throw new IllegalArgumentException("No se pudo guardar el usuario. Comprueba el correo y vuelve a intentarlo.");
        }
    }

    public boolean eliminar(Integer id) {
        if (usuarioRepository.existsById(id)) {
            usuarioRepository.deleteById(id);
            return true;
        }
        return false;
    }

    @Transactional(readOnly = true)
    public long contarClientes() {
        return usuarioRepository.countByRolNombreIgnoreCase("CLIENTE");
    }
}
