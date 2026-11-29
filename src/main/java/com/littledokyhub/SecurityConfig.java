package com.littledokyhub;

import com.littledokyhub.repository.UsuarioRepository;
import com.littledokyhub.security.JwtAuthenticationFilter;
import com.littledokyhub.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.function.Supplier;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.DelegatingAuthenticationEntryPoint;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.session.SessionManagementFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;

@Configuration
public class SecurityConfig {
        @Bean
        PasswordEncoder passwordEncoder() {
                return new LegacyAwarePasswordEncoder();
        }

        @Bean
        UserDetailsService users(UsuarioRepository repo) {
                return email -> repo.findByEmail(email.trim().toLowerCase(java.util.Locale.ROOT))
                                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                                .map(u -> User.withUsername(u.getEmail()).password(u.getPassword())
                                                .roles(u.getRol().getNombre())
                                                .build())
                                .orElseThrow(() -> new UsernameNotFoundException("Credenciales incorrectas"));
        }

        @Bean
        AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
                return configuration.getAuthenticationManager();
        }

        @Bean
        SecurityFilterChain security(HttpSecurity http, UsuarioRepository repo, PasswordEncoder passwordEncoder,
                        UserDetailsService users, JwtService jwt) throws Exception {
                CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
                csrfRepository.setCookiePath("/");

                LinkedHashMap<RequestMatcher, AuthenticationEntryPoint> entryPoints = new LinkedHashMap<>();
                entryPoints.put(new AntPathRequestMatcher("/api/**"),
                                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED));
                var entryPoint = new DelegatingAuthenticationEntryPoint(entryPoints);
                entryPoint.setDefaultEntryPoint(new LoginUrlAuthenticationEntryPoint("/login"));

                return http
                                // Sin sesión HTTP: la identidad viaja en el JWT.
                                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                                // El token CSRF pasa a una cookie porque ya no hay HttpSession.
                                .csrf(c -> c.csrfTokenRepository(csrfRepository)
                                .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler())
                                                .ignoringRequestMatchers(new AntPathRequestMatcher("/api/auth/login", "POST")))
                                // Validar el JWT de una petición no equivale a iniciar sesión ni renueva el CSRF.
                                .addFilterAfter(new JwtAuthenticationFilter(jwt, users), SessionManagementFilter.class)
                                .exceptionHandling(e -> e.authenticationEntryPoint(entryPoint))
                                .authorizeHttpRequests(a -> a
                                                .requestMatchers("/administracion", "/administracion/**")
                                                .hasRole("ADMIN")
                                                .requestMatchers("/checkout", "/checkout/**", "/pedidos", "/pedidos/**", "/cuenta",
                                                                "/cuenta/**",
                                                                "/api/auth/me")
                                                .authenticated()
                                                .anyRequest().permitAll())
                                .formLogin(f -> f.loginPage("/login").usernameParameter("email")
                                                .successHandler((request, response, authentication) -> {
                                                        String submittedPassword = request.getParameter("password");
                                                        if (submittedPassword != null) {
                                                                repo.findByEmail(authentication.getName())
                                                                                .filter(usuario -> passwordEncoder
                                                                                                .upgradeEncoding(usuario
                                                                                                                .getPassword()))
                                                                                .ifPresent(usuario -> {
                                                                                        usuario.setPassword(
                                                                                                        passwordEncoder
                                                                                                                        .encode(submittedPassword));
                                                                                        repo.save(usuario);
                                                                                });
                                                        }
                                                        // Emite el JWT en una cookie HttpOnly.
                                                        jwt.addCookie(request, response, jwt.generateToken(
                                                                        (UserDetails) authentication.getPrincipal()));
                                                        boolean admin = authentication.getAuthorities().stream()
                                                                        .anyMatch(a -> "ROLE_ADMIN"
                                                                                        .equals(a.getAuthority()));
                                                        response.sendRedirect(request.getContextPath()
                                                                        + (admin ? "/administracion" : "/categorias"));
                                                }).permitAll())
                                .logout(l -> l.logoutUrl("/logout")
                                                .deleteCookies("DOKY_CART", JwtService.COOKIE_NAME, "JSESSIONID")
                                                .logoutSuccessUrl("/login?logout"))
                                .build();
        }

        private static final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {
                private final CsrfTokenRequestAttributeHandler plain = new CsrfTokenRequestAttributeHandler();
                private final XorCsrfTokenRequestAttributeHandler xor = new XorCsrfTokenRequestAttributeHandler();

                @Override
                public void handle(HttpServletRequest request, HttpServletResponse response,
                                Supplier<CsrfToken> deferredCsrfToken) {
                        xor.handle(request, response, deferredCsrfToken);
                        deferredCsrfToken.get();
                }

                @Override
                public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
                        return StringUtils.hasText(request.getHeader(csrfToken.getHeaderName()))
                                        ? plain.resolveCsrfTokenValue(request, csrfToken)
                                        : xor.resolveCsrfTokenValue(request, csrfToken);
                }
        }
}
