package com.littledokyhub.security;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:jwt-security;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class JwtSecurityIntegrationTests {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate db;
    @Autowired EntityManager entities;
    @Autowired PasswordEncoder passwords;
    @Autowired ObjectMapper json;

    @Test
    void apiMeSinTokenDevuelve401() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void apiMeConTokenInvalidoDevuelve401() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer token-falso"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginApiConCredencialesIncorrectasDevuelve401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"nadie@test.pe","password":"mala"}
                        """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void administracionSinTokenRedirigeAlLogin() throws Exception {
        mvc.perform(get("/administracion")).andExpect(status().is3xxRedirection());
    }

    @Test
    @Transactional
    void loginWebYLogoutEliminanLaCookieConCsrfValido() throws Exception {
        crearCliente();
        MvcResult loginPage = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        MvcResult login = mvc.perform(post("/login")
                .cookie(cookieCsrf(loginPage))
                .param("_csrf", tokenFormulario(loginPage, "/login"))
                .param("email", "jwt@test.pe")
                .param("password", "Password123!"))
                .andExpect(redirectedUrl("/categorias"))
                .andExpect(cookie().exists(JwtService.COOKIE_NAME))
                .andReturn();
        Cookie jwt = login.getResponse().getCookie(JwtService.COOKIE_NAME);
        MvcResult page = mvc.perform(get("/pedidos").cookie(jwt))
                .andExpect(status().isOk())
                .andReturn();
        mvc.perform(post("/logout").cookie(jwt, cookieCsrf(page))
                .param("_csrf", tokenFormulario(page, "/logout")))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(cookie().maxAge(JwtService.COOKIE_NAME, 0));
        mvc.perform(get("/pedidos")).andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    void logoutRechazaPostSinTokenCsrf() throws Exception {
        mvc.perform(post("/logout")).andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void formulariosDeCuentaSiguenValidosDespuesDeNavegarConJwt() throws Exception {
        crearCliente();
        MvcResult loginPage = mvc.perform(get("/login")).andReturn();
        MvcResult login = mvc.perform(post("/login").cookie(cookieCsrf(loginPage))
                .param("_csrf", tokenFormulario(loginPage, "/login"))
                .param("email", "jwt@test.pe").param("password", "Password123!"))
                .andExpect(redirectedUrl("/categorias")).andReturn();
        Cookie jwt = login.getResponse().getCookie(JwtService.COOKIE_NAME);
        MvcResult account = mvc.perform(get("/cuenta").cookie(jwt))
                .andExpect(status().isOk()).andReturn();
        Cookie csrf = cookieCsrf(account);

        mvc.perform(get("/categorias").cookie(jwt, csrf)).andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("XSRF-TOKEN"));
        mvc.perform(post("/cuenta/password").cookie(jwt, csrf)
                .param("_csrf", tokenFormulario(account, "/cuenta/password"))
                .param("actual", "Password123!").param("nueva", "NuevaPassword456!"))
                .andExpect(redirectedUrl("/cuenta"));
        entities.flush();
        String savedPassword = db.queryForObject("select password from usuarios where email = ?", String.class,
                "jwt@test.pe");
        assertTrue(passwords.matches("NuevaPassword456!", savedPassword));

        mvc.perform(post("/logout").cookie(jwt, csrf)
                .param("_csrf", tokenFormulario(account, "/logout")))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(cookie().maxAge(JwtService.COOKIE_NAME, 0));
        mvc.perform(get("/login").param("logout", ""))
                .andExpect(content().string(containsString("Cerraste sesión.")));
    }

    @Test
    @Transactional
    void apiEmiteJwtValidoYProtegeLaIdentidad() throws Exception {
        crearCliente();
        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"jwt@test.pe","password":"Password123!"}
                        """))
                .andExpect(status().isOk()).andReturn();
        String token = json.readTree(login.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("jwt@test.pe"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_CLIENTE"));
    }

    private void crearCliente() {
        db.update("insert into roles(id,nombre) values(701,'CLIENTE')");
        db.update("insert into usuarios(nombre,email,password,activo,rol_id) values(?,?,?,?,?)",
                "Cliente JWT", "jwt@test.pe", passwords.encode("Password123!"), true, 701);
    }

    private Cookie cookieCsrf(MvcResult page) {
        Cookie cookie = page.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie, "La página debe emitir la cookie CSRF");
        return cookie;
    }

    private String tokenFormulario(MvcResult page, String ruta) throws Exception {
        String html = page.getResponse().getContentAsString();
        Matcher form = Pattern.compile("(?is)<form[^>]*action=\"" + Pattern.quote(ruta) + "\"[^>]*>(.*?)</form>")
                .matcher(html);
        assertTrue(form.find(), "Debe existir el formulario " + ruta);
        Matcher token = Pattern.compile("name=\"_csrf\"\\s+value=\"([^\"]+)\"").matcher(form.group(1));
        assertTrue(token.find(), "El formulario debe incluir el token CSRF");
        return token.group(1);
    }
}

