package com.panol.demo.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        String operatorAuthority = Role.OPERATOR.asAuthority();
        String viewerAuthority = Role.VIEWER.asAuthority();

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        // Sin credencial o token inválido/vencido -> 401 Unauthorized
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                        // Autenticado pero sin permiso para el rol (ej. VIEWER intentando escribir) -> 403 Forbidden
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                response.sendError(HttpStatus.FORBIDDEN.value(), "Acceso denegado para tu rol actual"))
                )
                .authorizeHttpRequests(auth -> auth
                        // Rutas públicas ya verificadas + vista web y recursos estáticos
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/styles.css",
                                "/roles.css",
                                "/auth-client.js",
                                "/herramientas.html",
                                "/herramientas.css",
                                "/herramientas.js",
                                "/css/**",
                                "/js/**",
                                "/api/auth/**",
                                "/error",
                                "/api/webhook/twilio/**",
                                "/api/webhook/whatsapp/**"
                        ).permitAll()

                        // Lectura permitida para VIEWER y OPERATOR:
                        // descarga de Excel, ruta de maquinarias y consolidado de remitos
                        .requestMatchers(HttpMethod.GET,
                                "/api/inventario/excel",
                                "/api/maquinarias/ruta/**",
                                "/api/remitos/consolidado/**",
                                "/api/herramientas",
                                "/api/herramientas/**"
                        ).hasAnyAuthority(operatorAuthority, viewerAuthority)

                        // Operaciones de escritura (ingresos, salidas, chat operativo, remitos, maquinarias): solo OPERATOR
                        .requestMatchers(HttpMethod.POST,
                                "/api/chat",
                                "/api/ingresos/**",
                                "/api/salidas/**",
                                "/api/movimientos/**",
                                "/api/remitos/**",
                                "/api/maquinarias/**",
                                "/api/herramientas",
                                "/api/herramientas/**",
                                "/api/stock/**"
                        ).hasAuthority(operatorAuthority)
                        .requestMatchers(HttpMethod.PUT,
                                "/api/ingresos/**",
                                "/api/salidas/**",
                                "/api/movimientos/**",
                                "/api/remitos/**",
                                "/api/maquinarias/**",
                                "/api/herramientas",
                                "/api/herramientas/**",
                                "/api/stock/**"
                        ).hasAuthority(operatorAuthority)
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/ingresos/**",
                                "/api/salidas/**",
                                "/api/movimientos/**",
                                "/api/remitos/**",
                                "/api/maquinarias/**",
                                "/api/herramientas",
                                "/api/herramientas/**",
                                "/api/stock/**"
                        ).hasAuthority(operatorAuthority)
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/ingresos/**",
                                "/api/salidas/**",
                                "/api/movimientos/**",
                                "/api/remitos/**",
                                "/api/maquinarias/**",
                                "/api/herramientas",
                                "/api/herramientas/**",
                                "/api/stock/**"
                        ).hasAuthority(operatorAuthority)

                        // Cualquier otra ruta privada requiere autenticación
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}