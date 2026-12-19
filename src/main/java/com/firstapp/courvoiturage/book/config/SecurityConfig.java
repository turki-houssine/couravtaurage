package com.firstapp.courvoiturage.book.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import jakarta.servlet.DispatcherType;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtFilter jwtFilter;

    // Origines Angular autorisées (voir app.cors.allowed-origins / CORS_ALLOWED_ORIGINS)
    @Value("${app.cors.allowed-origins:http://localhost:4200}")
    private List<String> originesAutorisees;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)

                .authorizeHttpRequests(auth -> auth
                        // Fin des réponses asynchrones (flux temps réel SSE) : la requête de départ
                        // a déjà été vérifiée avec le JWT
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/uploads/**").permitAll()

                        // Routes publiques - Messages / Conversations
                        // ⚠️ Le préfixe réel est /api/messages (voir MessageController)
                        // "/**" est nécessaire pour couvrir les sous-segments (ex: /recherche)
                        .requestMatchers("/api/messages/conversations/**").permitAll()
                        .requestMatchers("/api/messages/conversation/**").permitAll()
                        .requestMatchers("/api/audio/**").permitAll()
                        .requestMatchers("/api/cookies/**").permitAll()
                        .requestMatchers("/api/cgu/**").permitAll()
                        .requestMatchers("/api/assistant/**").authenticated()
                        .requestMatchers("/api/messages/non-lus/**").permitAll()

                        // Routes publiques - Utilisateur
                        .requestMatchers(
                                "/user/creerCompte",
                                "/user/existe",
                                "/user/verifier-email",
                                "/user/utulisateurDetaille",
                                "/user/mot-de-passe-oublie",
                                "/user/refresh-token",
                                "/user/logout",
                                "/user/reinitialiser-mot-de-passe",
                                "/user/renvoyer-verification",
                                "/user/statut-verification"

                        ).permitAll()
                        .requestMatchers("/api/stats/page-vue").permitAll()
                        // 🆕 AJOUTÉ — Page Contact
                        // GET coordonnées = public (adresse/email/tel affichés sans être connecté)
                        .requestMatchers(HttpMethod.GET, "/api/contact/coordonnees").permitAll()
                        // POST envoi du formulaire = JWT requis (pas de permitAll ici -> retombe
                        // automatiquement sur .anyRequest().authenticated() plus bas)
                        .requestMatchers(HttpMethod.POST, "/api/contact").authenticated()

                        // Autres routes publiques
                        .requestMatchers(
                                "/trajets/**",
                                "/api/avis/**",
                                "/api/notifications/**",
                                "/api/reservations/**",
                                "/api/demandes-amis/**",
                                "/vehicules/**"
                        ).permitAll()

                        // Routes Admin
                        .requestMatchers("/user/admin/**", "/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")

                        .anyRequest().authenticated()
                );

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(originesAutorisees.stream().map(String::trim).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}