package com.yokaiworks.kon_backend.config;

import com.yokaiworks.kon_backend.auth.filter.JwtAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/**
 * Spring Security konfigürasyonu.
 * JWT tabanlı stateless auth — session yok, cookie yok.
 *
 * @EnableMethodSecurity ile @PreAuthorize kullanabiliyoruz:
 * @PreAuthorize("hasRole('ADMIN')") gibi.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // JWT kullandığımız için CSRF'e gerek yok
                .csrf(AbstractHttpConfigurer::disable)

                // Stateless — session tutmuyoruz
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // 401 için JSON friendly response
                .exceptionHandling(ex ->
                        ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                )

                .authorizeHttpRequests(auth -> auth
                        // Auth endpoint'leri herkese açık
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/refresh").permitAll()

                        // Anime/manga verilerini okumak herkese açık
                        .requestMatchers(HttpMethod.GET, "/api/anime/**", "/api/manga/**", "/api/media/**").permitAll()

                        // Admin endpoint'leri
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        // Moderatör endpoint'leri
                        .requestMatchers("/api/mod/**").hasAnyRole("MOD", "ADMIN")

                        // Geri kalan her şey giriş gerektirir
                        .anyRequest().authenticated()
                )

                // JWT filter'ı Spring Security'nin kendi filter'ından önce ekle
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt — industry standard, brute-force'a karşı dayanıklı
        return new BCryptPasswordEncoder();
    }
}