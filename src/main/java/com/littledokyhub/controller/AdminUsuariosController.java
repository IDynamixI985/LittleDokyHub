package com.littledokyhub.controller;

import com.littledokyhub.form.UsuarioAdminForm;
import com.littledokyhub.model.Usuario;
import com.littledokyhub.repository.RolRepository;
import com.littledokyhub.service.UsuarioService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/administracion/usuarios")
public class AdminUsuariosController {
    private final UsuarioService usuarios;
    private final RolRepository roles;

    public AdminUsuariosController(UsuarioService usuarios, RolRepository roles) {
        this.usuarios = usuarios;
        this.roles = roles;
    }

    @GetMapping
    String listar(Model model) {
        model.addAttribute("usuarios", usuarios.listar());
        return "admin/usuarios";
    }

    @GetMapping({"/nuevo", "/{id}/editar"})
    String formulario(@PathVariable(required = false) Integer id, Model model) {
        UsuarioAdminForm form = new UsuarioAdminForm("", "", "", null, true, null);
        if (id != null) {
            Usuario usuario = usuarios.buscarPorId(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
            form = new UsuarioAdminForm(usuario.getNombre(), usuario.getEmail(), usuario.getTelefono(),
                    usuario.getRol().getId(), Boolean.TRUE.equals(usuario.getActivo()), null);
        }
        model.addAttribute("usuarioForm", form);
        return editar(id, model);
    }

    @PostMapping({"/nuevo", "/{id}/editar"})
    String guardar(@PathVariable(required = false) Integer id,
            @Valid @ModelAttribute("usuarioForm") UsuarioAdminForm form, BindingResult errores,
            Principal principal, Model model, RedirectAttributes flash) {
        String password = form.password();
        if (id == null || (password != null && !password.isEmpty())) {
            if (password == null || password.isBlank() || password.length() < 8
                    || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                errores.rejectValue("password", "password.longitud",
                        "Usa al menos 8 caracteres y un máximo de 72 bytes.");
            }
        }
        if (errores.hasErrors()) {
            return editar(id, model);
        }
        var rol = roles.findById(form.rolId());
        if (rol.isEmpty()) {
            errores.rejectValue("rolId", "rol.invalido", "Selecciona un rol válido.");
            return editar(id, model);
        }
        var usuario = new Usuario(id, form.nombre(), form.email(),
                password, form.telefono(), rol.get(), form.activo());
        try {
            usuarios.guardarComoAdministrador(usuario, principal.getName());
        } catch (IllegalArgumentException ex) {
            errores.reject("usuario.invalido", ex.getMessage());
            return editar(id, model);
        } catch (DataIntegrityViolationException ex) {
            errores.reject("usuario.conflicto", "El correo ya está en uso o los datos cambiaron. Inténtalo nuevamente.");
            return editar(id, model);
        }
        flash.addFlashAttribute("exito", "Usuario guardado.");
        return "redirect:/administracion/usuarios";
    }

    private String editar(Integer id, Model model) {
        model.addAttribute("usuarioId", id);
        model.addAttribute("roles", roles.findAll());
        return "admin/usuario-editar";
    }
}
