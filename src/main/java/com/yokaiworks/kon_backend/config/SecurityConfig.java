package com.yokaiworks.kon_backend.config;

import com.yokaiworks.kon_backend.auth.filter.JwtAuthFilter;
import com.yokaiworks.kon_backend.auth.service.AuthService;
import com.yokaiworks.kon_backend.internal.InternalKeyFilter;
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

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

/**
 * Spring Security konfigürasyonu.
 * JWT tabanlı stateless auth — session yok, cookie yok.
 *
 * @EnableMethodSecurity ile @PreAuthorize kullanabiliyoruz:
 *                       @PreAuthorize("hasRole('ADMIN')") gibi.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final JwtAuthFilter jwtAuthFilter;
    private final InternalKeyFilter internalKeyFilter;

    @Value("${cors.allowed-origins}")
    private String allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CORS desteği (Local & Chrome Extension istekleri için)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // JWT kullandığımız için CSRF'e gerek yok
                .csrf(AbstractHttpConfigurer::disable)

                // Stateless — session tutmuyoruz
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // 401 için JSON friendly response
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))

                .authorizeHttpRequests(auth -> auth
                        // Auth endpoint'leri herkese açık
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/refresh").permitAll()

                        // Media okuma herkese açık
                        .requestMatchers(HttpMethod.GET, "/api/anime/**", "/api/manga/**", "/api/media/**", "/api/genres").permitAll()

                        // WatchParty listesi herkese açık
                        .requestMatchers(HttpMethod.GET, "/api/watchparties/**").permitAll()

                        // Internal endpoint — InternalKeyFilter halleder, Spring Security pass
                        .requestMatchers("/api/internal/**").permitAll()

                        // Forum okuma herkese açık
                        .requestMatchers(HttpMethod.GET, "/api/forum/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/media/*/threads").permitAll()

                        // Yorumlar ve puan özeti herkese açık, yazma giriş gerektirir
                        .requestMatchers(HttpMethod.GET, "/api/media/*/comments").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/media/*/score").permitAll()

                        // Public profil ve listeler herkese açık
                        .requestMatchers(HttpMethod.GET, "/api/users/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/lists/**").permitAll()

                        // Kendi listesi — giriş gerekli
                        .requestMatchers("/api/me/**").authenticated()

                        // Admin endpoint'leri
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        // Moderatör endpoint'leri
                        .requestMatchers("/api/mod/**").hasAnyRole("MOD", "ADMIN")

                        // Geri kalan her şey giriş gerektirir
                        .anyRequest().authenticated())

                // JWT filter'ı Spring Security'nin kendi filter'ından önce ekle
                .addFilterBefore(internalKeyFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt — industry standard, brute-force'a karşı dayanıklı
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}