package com.example.unstoppable.config;

import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * The offline sync API answers JSON. Without its own chain, an expired
     * session would be redirected to the interactive login page, which the
     * service worker/offline page cannot use.
     */
    @Bean
    @Order(1)
    SecurityFilterChain offlineApiSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/**");
        http.authorizeHttpRequests(requests -> requests.anyRequest().authenticated());
        // The offline page is a same-origin static page, so it can read the
        // non-HttpOnly XSRF-TOKEN cookie and echo it in the header. That keeps
        // CSRF protection on instead of exempting the JSON API.
        http.csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()));
        // setStatus, not sendError: sendError triggers an ERROR dispatch to
        // /error, which the interactive chain would turn into a login redirect.
        http.exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(
                (request, response, exception) -> response
                        .setStatus(HttpServletResponse.SC_UNAUTHORIZED)));
        return http.build();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            ClientRegistrationRepository clientRegistrationRepository) throws Exception {
        http.authorizeHttpRequests(requests -> requests
                .requestMatchers("/", "/login", "/join/**", "/error",
                        "/actuator/health", "/actuator/health/**", "/favicon.ico",
                        "/styles/**", "/images/**", "/icons/**", "/VAADIN/**",
                        "/offline.html", "/offline/**", "/manifest.webmanifest",
                        "/sw.js", "/sw-runtime-resources-precache.js")
                .permitAll());

        http.oauth2Login(login -> login
                .authorizationEndpoint(endpoint -> endpoint
                        .authorizationRequestResolver(
                                new RegisterAwareAuthorizationRequestResolver(
                                        clientRegistrationRepository)))
                .defaultSuccessUrl("/campaigns", false));

        http.with(VaadinSecurityConfigurer.vaadin(), vaadin -> vaadin
                .oauth2LoginPage("/oauth2/authorization/keycloak", "{baseUrl}")
                .defaultSuccessUrl("/campaigns", false)
                .anyRequest(requests -> requests.authenticated()));

        return http.build();
    }
}
