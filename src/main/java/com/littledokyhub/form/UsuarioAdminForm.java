package com.littledokyhub.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record UsuarioAdminForm(
        @NotBlank @Size(min = 3, max = 100) String nombre,
        @NotBlank @Email @Size(max = 100) String email,
        @Size(max = 15) String telefono,
        @NotNull Integer rolId,
        boolean activo,
        String password) {

    public UsuarioAdminForm {
        nombre = nombre == null ? null : nombre.trim();
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
