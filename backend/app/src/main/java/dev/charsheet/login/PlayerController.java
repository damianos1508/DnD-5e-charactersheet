package dev.charsheet.login;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PlayerController {

    /**
     * Whether this instance has a login, and who is logged in. The ID tells players apart, because Discord's display
     * names are not unique; it is null for a guest.
     */
    record Me(boolean loginEnabled, String id, String name) {
    }

    private final CurrentPlayer player;

    PlayerController(CurrentPlayer player) {
        this.player = player;
    }

    /** The frontend asks first, so this also hands out the CSRF cookie that writing requests echo. */
    @GetMapping("/api/me")
    Me me(CsrfToken csrf) {
        csrf.getToken();
        return new Me(player.loginEnabled(), player.id().orElse(null), player.name().orElse(null));
    }
}
