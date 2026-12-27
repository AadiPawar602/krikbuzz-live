
package com.krikbuzz.backend.config;

import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

        private final List<String> allowedOrigins;

        public SecurityConfig(
                        @Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {

                this.allowedOrigins = Arrays.stream(
                                allowedOrigins.split(","))
                                .map(String::trim)
                                .filter(origin -> !origin.isBlank())
                                .distinct()
                                .toList();
        }

        @Bean
        public SecurityFilterChain securityFilterChain(
                        HttpSecurity http,
                        JwtAuthenticationFilter jwtAuthenticationFilter)
                        throws Exception {

                http
                                .cors(cors -> cors.configurationSource(
                                                corsConfigurationSource()))

                                .csrf(csrf -> csrf.disable())

                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(
                                                                SessionCreationPolicy.STATELESS))

                                .formLogin(form -> form.disable())

                                .httpBasic(basic -> basic.disable())

                                .authorizeHttpRequests(auth -> auth

                                                .dispatcherTypeMatchers(
                                                                DispatcherType.ERROR)
                                                .permitAll()

                                                // CORS preflight requests.
                                                .requestMatchers(
                                                                HttpMethod.OPTIONS, "/**")
                                                .permitAll()

                                                // Public application endpoints.
                                                .requestMatchers(
                                                                "/error",
                                                                "/api/health",
                                                                "/api/auth/signup",
                                                                "/api/auth/login")
                                                .permitAll()

                                                // Public server clock calibration.
                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/time")
                                                .permitAll()

                                                // Admin-only manual simulation.
                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/matches/*/simulate")
                                                .hasRole("ADMIN")

                                                // Fan-only write operations.
                                                .requestMatchers(
                                                                HttpMethod.POST,
                                                                "/api/matches/*/predictions",
                                                                "/api/matches/*/chat",
                                                                "/api/matches/*/ask")
                                                .hasRole("FAN")

                                                // Fan-only chat history.
                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/matches/*/chat")
                                                .hasRole("FAN")

                                                // Public match information.
                                                .requestMatchers(
                                                                HttpMethod.GET,
                                                                "/api/matches",
                                                                "/api/matches/*/scoreboard",
                                                                "/api/matches/*/balls",
                                                                "/api/matches/*/balls/recent",
                                                                "/api/matches/*/commentary",
                                                                "/api/matches/*/leaderboard")
                                                .permitAll()

                                                // Read-only WebSocket connections.
                                                .requestMatchers(
                                                                "/ws",
                                                                "/ws/chat")
                                                .permitAll()

                                                // All other endpoints require authentication.
                                                .anyRequest()
                                                .authenticated())

                                .addFilterBefore(
                                                jwtAuthenticationFilter,
                                                UsernamePasswordAuthenticationFilter.class);

                return http.build();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {

                CorsConfiguration configuration = new CorsConfiguration();

                configuration.setAllowedOrigins(allowedOrigins);

                configuration.setAllowedMethods(
                                List.of(
                                                "GET",
                                                "POST",
                                                "PUT",
                                                "DELETE",
                                                "OPTIONS"));

                configuration.setAllowedHeaders(
                                List.of("*"));

                configuration.setAllowCredentials(true);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

                source.registerCorsConfiguration(
                                "/**", configuration);

                return source;
        }
}
