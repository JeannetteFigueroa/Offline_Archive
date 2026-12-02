package cl.offlinearchive.config;

import cl.offlinearchive.auth.jwt.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${app.cors.allowed-origins}") List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) -> response.setStatus(401))
                        .accessDeniedHandler((request, response, failure) -> response.setStatus(403)))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 1. Documentación Swagger / OpenAPI
                        .requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**",
                                "/v3/api-docs"
                        ).permitAll()

                        // 2. Endpoints de autenticación públicos versionados v1
                        .requestMatchers(
                                "/v1/auth/login",
                                "/v1/auth/registro",
                                "/v1/auth/refresh",
                                "/v1/auth/logout"
                        ).permitAll()

                        // Rutas administrativas antes de las reglas públicas del catálogo
                        .requestMatchers("/v1/admin/**", "/v1/productos/admin/**", "/v1/pedidos/admin/**", "/v1/contacto/admin/**").hasRole("ADMIN")

                        // 3. Catálogo, ubicaciones y opciones de compra públicas (GET)
                        .requestMatchers(HttpMethod.GET, 
                                "/v1/productos/**", 
                                "/v1/categorias/**", 
                                "/v1/ubicaciones/**", 
                                "/v1/pedidos/tipos-entrega", 
                                "/v1/pedidos/metodos-pago"
                        ).permitAll()

                        // 4. Procesamiento de pedidos y formulario de contacto (Público)
                        .requestMatchers(HttpMethod.POST, "/v1/pedidos", "/v1/contacto").permitAll()

                        // 5. Operaciones de escritura en catálogo requieren ROL ADMIN
                        .requestMatchers(HttpMethod.POST, "/v1/productos/**", "/v1/categorias/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/v1/productos/**", "/v1/categorias/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/v1/productos/**", "/v1/categorias/**").hasRole("ADMIN")

                        // 6. Perfil, cambio de contraseña y mis pedidos requieren autenticación
                        .requestMatchers("/v1/auth/perfil", "/v1/auth/cambiar-password", "/v1/pedidos/mis-pedidos").authenticated()

                        // 8. Cualquier otra petición requiere autenticación
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "X-Requested-With", "Origin"));
        configuration.setExposedHeaders(List.of("Set-Cookie", "Authorization"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
