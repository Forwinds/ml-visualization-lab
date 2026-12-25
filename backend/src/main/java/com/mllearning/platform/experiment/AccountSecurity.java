package com.mllearning.platform.experiment;

import java.util.Locale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@Configuration
public class AccountSecurity {
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService accounts(JdbcClient jdbc) {
        return username -> jdbc.sql("SELECT username, password_hash FROM users WHERE username = :name")
                .param("name", username.toLowerCase(Locale.ROOT))
                .query((row, index) -> User.withUsername(row.getString("username"))
                        .password(row.getString("password_hash")).roles("USER").build())
                .optional().orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers("/api/experiments/*/step"))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/experiments/**", "/api/auth/session").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/experiments/*/step", "/api/auth/register").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/experiments", "/api/experiments/*").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/api/experiments/*", "/api/experiments/*/*").authenticated()
                        .requestMatchers("/api/me/experiments/*", "/api/me/experiments/*/*").authenticated()
                        .requestMatchers("/error").permitAll()
                        .anyRequest().denyAll())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, failure) -> response.setStatus(401)))
                .formLogin(form -> form.loginProcessingUrl("/api/auth/login")
                        .successHandler((request, response, authentication) -> response.setStatus(204))
                        .failureHandler((request, response, failure) -> response.setStatus(401)).permitAll())
                .logout(logout -> logout.logoutUrl("/api/auth/logout").deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
                .build();
    }

    static String username() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof User user ? user.getUsername() : null;
    }

    @RestController
    @RequestMapping("/api/auth")
    public static class Accounts {
        private final JdbcClient jdbc;
        private final PasswordEncoder encoder;

        public Accounts(JdbcClient jdbc, PasswordEncoder encoder) {
            this.jdbc = jdbc;
            this.encoder = encoder;
        }

        public record Registration(@NotNull @Pattern(regexp = "[a-zA-Z0-9_]{3,32}") String username,
                                   @NotNull @Size(min = 12, max = 64) String password) {}
        public record Session(String username, String csrfToken) {}

        @GetMapping("/session")
        public Session session(CsrfToken token) {
            return new Session(username(), token.getToken());
        }

        @PostMapping("/register")
        @ResponseStatus(HttpStatus.CREATED)
        public void register(@Valid @RequestBody Registration form) {
            if (form.password().isBlank() || form.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            try {
                jdbc.sql("INSERT INTO users (username, password_hash) VALUES (:name, :hash)")
                        .param("name", form.username().toLowerCase(Locale.ROOT))
                        .param("hash", encoder.encode(form.password())).update();
            } catch (DuplicateKeyException duplicate) {
                throw new ResponseStatusException(HttpStatus.CONFLICT);
            }
        }
    }
}
