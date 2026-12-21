package dev.charsheet.login;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

/**
 * Login with Discord if this instance has a Discord application, otherwise none: then every character belongs to one
 * local player, for development on one's own machine (ADR 16).
 */
@Configuration
class LoginConfig {

    @Bean
    @ConditionalOnExpression("!'${charsheet.login.discord-client-id:}'.isBlank()")
    ClientRegistrationRepository discord(@Value("${charsheet.login.discord-client-id}") String clientId,
            @Value("${charsheet.login.discord-client-secret}") String clientSecret) {
        return new InMemoryClientRegistrationRepository(ClientRegistration.withRegistrationId("discord")
                .clientName("Discord")
                .clientId(clientId)
                .clientSecret(clientSecret)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                // The user's ID and name only: no email address, no servers.
                .scope("identify")
                .authorizationUri("https://discord.com/oauth2/authorize")
                .tokenUri("https://discord.com/api/oauth2/token")
                .userInfoUri("https://discord.com/api/users/@me")
                .userNameAttributeName("id")
                .build());
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, CurrentPlayer player) throws Exception {
        // The session cookie is HttpOnly; writing requests echo the XSRF-TOKEN cookie as a header.
        http.csrf(csrf -> csrf.spa())
                // The API answers 401 instead of redirecting to a login page; the frontend offers the login.
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                // Nothing to resume after a 401, and every saved request would start a session.
                .requestCache(cache -> cache.disable())
                .logout(logout -> logout.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler()));
        if (player.loginEnabled()) {
            // Guests calculate and search like players, but keep their characters in the browser.
            http.authorizeHttpRequests(requests -> requests
                            .requestMatchers("/api/characters/**").authenticated()
                            .anyRequest().permitAll())
                    .oauth2Login(login -> login.defaultSuccessUrl("/", true).failureUrl("/?login=failed"));
        } else {
            http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
        }
        return http.build();
    }
}
