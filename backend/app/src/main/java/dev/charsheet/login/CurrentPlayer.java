package dev.charsheet.login;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Who is asking, and so whose characters a request may see. */
@Component
public class CurrentPlayer {

    /** The owner of every character on an instance without login. */
    static final String LOCAL = "local";

    private static final Logger LOG = LoggerFactory.getLogger(CurrentPlayer.class);

    private final boolean loginEnabled;

    CurrentPlayer(ObjectProvider<ClientRegistrationRepository> discord) {
        this.loginEnabled = discord.getIfAvailable() != null;
        if (!loginEnabled) {
            LOG.warn("Login is off: every character belongs to one local player. "
                    + "Set DISCORD_CLIENT_ID before anyone else can reach this instance.");
        }
    }

    public boolean loginEnabled() {
        return loginEnabled;
    }

    /** "discord:" and the Discord user ID when logged in, "local" without login, empty for a guest. */
    public Optional<String> id() {
        return loginEnabled ? discordUser().map(user -> "discord:" + user.getName()) : Optional.of(LOCAL);
    }

    /** For stored characters, which the security configuration lets only players reach. */
    public String owner() {
        return id().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    /** The Discord display name, or the user name if there is none. Kept in the session, never stored. */
    public Optional<String> name() {
        return discordUser().map(user -> Optional.ofNullable(user.<String>getAttribute("global_name"))
                .orElseGet(() -> user.getAttribute("username")));
    }

    private static Optional<OAuth2User> discordUser() {
        return SecurityContextHolder.getContext().getAuthentication() instanceof OAuth2AuthenticationToken token
                ? Optional.of(token.getPrincipal())
                : Optional.empty();
    }
}
