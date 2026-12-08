package com.worksy.modules.auth.config;

import com.worksy.modules.auth.security.JwtAuthenticationFilter;
import com.worksy.modules.auth.security.RestAccessDeniedHandler;
import com.worksy.modules.auth.security.RestAuthenticationEntryPoint;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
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

/**
 * Stateless Spring Security configuration using BCrypt passwords, JWT Bearer tokens,
 * and role-based access control.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
@EnableConfigurationProperties({JwtProperties.class, AuthBootstrapProperties.class})
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:5173,http://127.0.0.1:5173}") List<String> allowedOrigins
    ) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/v1/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/departments/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/roles").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/employees", "/api/v1/employees/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/v1/employees").hasAnyRole("ADMIN", "HR_MANAGER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/employees/*").hasAnyRole("ADMIN", "HR_MANAGER")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/employees/*/status").hasAnyRole("ADMIN", "HR_MANAGER")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/auth/employees/*/password").hasAnyRole("ADMIN", "HR_MANAGER")
                        .requestMatchers("/api/v1/posts/**").authenticated()
                        .requestMatchers("/api/v1/attendance/**", "/api/v1/leaves/**", "/api/v1/notifications/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/tickets").hasAnyRole("SUPPORT_AGENT", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/tickets/*/assign", "/api/v1/tickets/*/priority", "/api/v1/tickets/*/status")
                        .hasAnyRole("SUPPORT_AGENT", "ADMIN")
                        .requestMatchers("/api/v1/tickets/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/hr-requests").hasAnyRole("HR_MANAGER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/hr-requests/*/review").hasAnyRole("HR_MANAGER", "ADMIN")
                        .requestMatchers("/api/v1/hr-requests/**", "/api/v1/channels/**", "/api/v1/messages/**").authenticated()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
