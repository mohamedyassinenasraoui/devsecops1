package com.devsecops.securenotes;

import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    UserDetailsService users(@Value("${NOTES_USER}") String user,
                             @Value("${NOTES_PASSWORD}") String password) {
        if (user.isBlank() || password.isBlank()) {
            throw new IllegalArgumentException("SecureNotes credentials are required");
        }
        return new InMemoryUserDetailsManager(User.withUsername(user)
                .password(new BCryptPasswordEncoder().encode(password))
                .roles("NOTES").build());
    }

    @Bean
    org.springframework.security.crypto.password.PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers("/", "/index.html", "/status.js", "/style.css", "/actuator/health").permitAll()
                    .requestMatchers("/api/**", "/actuator/prometheus").authenticated()
                    .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; frame-ancestors 'none'; base-uri 'none'; object-src 'none'")))
                .build();
    }
}
