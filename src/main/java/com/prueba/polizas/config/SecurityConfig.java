package com.prueba.polizas.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prueba.polizas.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.util.Base64;
import java.util.List;

/**
 * Seguridad de la API:
 * - Autenticación de usuarios con JWT (Bearer) emitido en POST /auth/login.
 * - Autorización por roles: lectura para ADMIN y CONSULTA, escritura solo ADMIN.
 * - El header x-api-key del enunciado se mantiene (lo valida {@link ApiKeyFilter}):
 *   la API key identifica a la aplicación cliente, el JWT al usuario.
 * - Stateless: sin sesiones ni cookies, por eso CSRF va deshabilitado.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final String jwtSecret;

    public SecurityConfig(@Value("${app.jwt.secret}") String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        AuthenticationEntryPoint entryPoint = (request, response, ex) ->
                escribirError(response, objectMapper, HttpStatus.UNAUTHORIZED,
                        "Autenticación requerida: token ausente, inválido o expirado", request.getRequestURI());
        AccessDeniedHandler accessDenied = (request, response, ex) ->
                escribirError(response, objectMapper, HttpStatus.FORBIDDEN,
                        "No tiene permisos para esta operación (requiere rol ADMIN)", request.getRequestURI());

        http
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // login y mock del CORE (sistema externo) abiertos
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers("/core-mock/**").permitAll()
                        // herramientas de desarrollo/monitoreo
                        .requestMatchers("/h2-console/**", "/swagger-ui.html", "/swagger-ui/**",
                                "/v3/api-docs/**", "/actuator/health").permitAll()
                        // el front Angular (estáticos + rutas de la SPA)
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/login", "/panel",
                                "/favicon.ico", "/*.js", "/*.css", "/media/**").permitAll()
                        // negocio: lectura para ambos roles, escritura solo ADMIN
                        .requestMatchers(HttpMethod.GET, "/polizas/**").hasAnyRole("ADMIN", "CONSULTA")
                        .requestMatchers(HttpMethod.POST, "/polizas/**", "/riesgos/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDenied))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDenied));

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveSecreta()));
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withSecretKey(claveSecreta())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    /** Convierte el claim "rol" del token en la autoridad ROLE_x de Spring. */
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt ->
                List.of(new SimpleGrantedAuthority("ROLE_" + jwt.getClaimAsString("rol"))));
        return converter;
    }

    private SecretKey claveSecreta() {
        return new SecretKeySpec(Base64.getDecoder().decode(jwtSecret), "HmacSHA256");
    }

    private void escribirError(HttpServletResponse response, ObjectMapper objectMapper,
                               HttpStatus status, String mensaje, String path) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                ErrorResponse.of(status.value(), status.getReasonPhrase(), mensaje, path)));
    }
}
