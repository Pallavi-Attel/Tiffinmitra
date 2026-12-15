
package com.tiffinmitra.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;

import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder encoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain chain(
            HttpSecurity http,
            JwtFilter f,
            @Qualifier("corsConfigurationSource")
            CorsConfigurationSource cors
    ) throws Exception {

        return http
            .csrf(c -> c.disable())
            .cors(c -> c.configurationSource(cors))

            .httpBasic(h -> h.disable())
            .formLogin(h -> h.disable())
            .logout(h -> h.disable())

            .sessionManagement(s ->
                s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            .exceptionHandling(e ->
                e.authenticationEntryPoint(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)
                )
            )

            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/error").permitAll()
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/menus").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/payments/webhook").permitAll()
                .anyRequest().authenticated()
            )

            .addFilterBefore(
                f,
                UsernamePasswordAuthenticationFilter.class
            )

            .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors-origins:}") String extraOrigins
    ) {

        var c = new CorsConfiguration();

        List<String> origins = new ArrayList<>(
            List.of(
                "http://localhost:*",
                "http://127.0.0.1:*"
            )
        );

        for (String o : extraOrigins.split(",")) {
            if (!o.isBlank()) {
                origins.add(o.trim());
            }
        }

        c.setAllowedOriginPatterns(origins);

        c.setAllowedMethods(
            List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        );

        c.setAllowedHeaders(List.of("*"));

        var s = new UrlBasedCorsConfigurationSource();
        s.registerCorsConfiguration("/**", c);

        return s;
    }
    @Bean
org.springframework.security.core.userdetails.UserDetailsService
userDetailsService() {
    return username -> {
        throw new org.springframework.security.core.userdetails.UsernameNotFoundException(
            "Default authentication is disabled"
        );
    };
}
}
