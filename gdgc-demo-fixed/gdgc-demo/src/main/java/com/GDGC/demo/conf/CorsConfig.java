package com.GDGC.demo.conf;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * CORS for pages hosted on another origin (Live Server, IntelliJ preview, Netlify...).
 * The built-in pages in /static are same-origin and do not need it.
 *
 * It must be a CorsConfigurationSource bean (not a WebMvcConfigurer) so Spring Security
 * answers the browser's preflight request BEFORE it asks for a login.
 * Add your deployed website URL in app.cors.allowed-origins.
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:63342,http://127.0.0.1:63342,http://127.0.0.1:5500,http://localhost:5500,http://localhost:3000,http://localhost:5173}")
            String[] origins
    ) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(origins));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
