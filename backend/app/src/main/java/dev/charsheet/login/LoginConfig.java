package dev.charsheet.login;

import java.time.Duration;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;

/**
 * Login with Discord if this instance has a Discord application, otherwise none: then every character belongs to one
 * local player, for development on one's own machine (ADR 16).
 */
@Configuration
class LoginConfig {

    private static final Logger LOG = LoggerFactory.getLogger(LoginConfig.class);
    private static final Set<String> THIS_COMPUTER = Set.of("localhost", "127.0.0.1", "[::1]");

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
                    .oauth2Login(login -> login.successHandler(finishedLogin()).failureHandler(failedLogin()));
        } else {
            http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll());
        }
        return http.build();
    }

    /**
     * Without a login, the app answers only under the names of the computer it runs on. A page of another site could
     * otherwise point its own name at 127.0.0.1 (DNS rebinding) and then read and change every character.
     */
    @Bean
    HttpFirewall firewall(CurrentPlayer player) {
        var firewall = new StrictHttpFirewall();
        firewall.setAllowedHostnames(name -> player.loginEnabled() || THIS_COMPUTER.contains(name));
        return firewall;
    }

    /**
     * To the start page. Only now does the session last a game evening without touching the sheet: one that merely
     * started a login ends after the short timeout in application.yaml.
     */
    static AuthenticationSuccessHandler finishedLogin() {
        var startPage = new SimpleUrlAuthenticationSuccessHandler("/");
        return (request, response, authentication) -> {
            request.getSession().setMaxInactiveInterval((int) Duration.ofHours(12).toSeconds());
            startPage.onAuthenticationSuccess(request, response, authentication);
        };
    }

    /** Back to the start page, which says so. The log tells a cancelled login from a wrong client secret. */
    private static AuthenticationFailureHandler failedLogin() {
        AuthenticationFailureHandler startPage = new SimpleUrlAuthenticationFailureHandler("/?login=failed");
        return (request, response, exception) -> {
            // The message repeats text from the address, and a line break in it could fake an entry of the log.
            LOG.warn("A login with Discord failed: {}",
                    String.valueOf(exception.getMessage()).replaceAll("\\p{Cntrl}", " "));
            startPage.onAuthenticationFailure(request, response, exception);
        };
    }
}
