package com.fingenius.chat.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration for FinGenius Chat Service.
 *
 * dev/demo profile: permits all requests (no auth needed for local development)
 * prod profile: enable JWT / OAuth2 as needed
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    @Profile({"dev", "demo"})
    SecurityFilterChain devSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configure(http))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }
}
