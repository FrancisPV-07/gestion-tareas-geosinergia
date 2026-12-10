package com.geosinergia.gestiontareas.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.http.HttpMethod;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                "/login",
                                "/css/**",
                                "/img/**",
                                "/images/**",
                                "/error",
                                "/favicon.ico")
                        .permitAll()

                        .requestMatchers("/colaboradores/**")
                        .hasRole("COORDINADOR")

                        // HU-13: DASHBOARD DEL COORDINADOR
                        .requestMatchers("/dashboard", "/dashboard/**")
                        .hasRole("COORDINADOR")

                        .requestMatchers(
                                "/tareas/nueva",
                                "/tareas/asignar",
                                "/tareas/administrar"
                        ).hasRole("COORDINADOR")

                        .requestMatchers("/tareas/mis-tareas")
                        .hasRole("COLABORADOR")

                        .requestMatchers("/tareas/*/detalle")
                        .hasAnyRole("COORDINADOR", "COLABORADOR")

                        // HU-06: EDITAR TAREA
                        .requestMatchers("/tareas/*/editar")
                        .hasRole("COORDINADOR")

                        .requestMatchers(HttpMethod.POST, "/tareas/*/cancelar")
                        .hasRole("COORDINADOR")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/tareas/*/reasignar")
                        .hasRole("COORDINADOR")

                        .requestMatchers(HttpMethod.POST, "/tareas/*/desasignar")
                        .hasRole("COORDINADOR")

                        // HU-09: TRANSICIONES DE ESTADO
                        .requestMatchers(HttpMethod.POST,
                                "/tareas/*/iniciar",
                                "/tareas/*/enviar-revision")
                        .hasRole("COLABORADOR")

                        .requestMatchers(HttpMethod.POST,
                                "/tareas/*/aprobar",
                                "/tareas/*/devolver")
                        .hasRole("COORDINADOR")

                        // HU-10: REGISTRAR OBSERVACIONES
                        .requestMatchers(
                                HttpMethod.POST,
                                "/tareas/*/observaciones")
                        .hasAnyRole("COORDINADOR", "COLABORADOR")

                        .anyRequest()
                        .authenticated()
                )

                .exceptionHandling(exception -> exception
                        .accessDeniedPage("/acceso-denegado")
                )

                .formLogin(form -> form

                        .loginPage("/login")

                        .loginProcessingUrl("/login")

                        .usernameParameter("correo")

                        .passwordParameter("password")

                        .defaultSuccessUrl("/", true)

                        .failureHandler((request, response, exception) -> {

                            String mensajeError;

                            if (exception instanceof DisabledException) {

                                mensajeError =
                                        "Tu cuenta se encuentra inactiva. "
                                        + "Comunícate con el coordinador "
                                        + "para solicitar acceso.";

                            } else {

                                mensajeError =
                                        "Correo o contraseña incorrectos.";
                            }

                            request.getSession(true)
                                    .setAttribute(
                                            "loginError",
                                            mensajeError);

                            response.sendRedirect(
                                    request.getContextPath()
                                            + "/login");
                        })

                        .permitAll()
                )

                .logout(logout -> logout

                        .logoutSuccessHandler(
                                (request,
                                 response,
                                 authentication) -> {

                                    request.getSession(true)
                                            .setAttribute(
                                                "logoutSuccess",
                                                true);

                                    response.sendRedirect(
                                            request.getContextPath()
                                                + "/login");
                                })

                        .permitAll()
                );

        return http.build();
    }
}