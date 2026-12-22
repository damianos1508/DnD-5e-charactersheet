package dev.charsheet.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import dev.charsheet.pdf.MiniForm;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The login with Discord: what guests and players may reach, and that players see only their own characters. */
@SpringBootTest(properties = {"content.open5e.mirror-on-startup=false",
        "charsheet.login.discord-client-id=test-client", "charsheet.login.discord-client-secret=test-secret"})
@Testcontainers
class LoginApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private static final RequestPostProcessor ALICE = player("1001", "alice", "Alice the Bold");
    private static final RequestPostProcessor BOB = player("1002", "bob", null);
    private static final RequestPostProcessor CAROL = player("1003", "carol", null);
    private static final RequestPostProcessor DAVE = player("1004", "dave", null);

    @Autowired
    private WebApplicationContext context;

    private MockMvcTester mvc;

    @DynamicPropertySource
    static void pdfTemplate(DynamicPropertyRegistry registry) throws IOException {
        Path form = MiniForm.write(Files.createTempDirectory("charsheet").resolve("form.pdf"));
        form.toFile().deleteOnExit();
        registry.add("charsheet.pdf.template", form::toString);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());
    }

    @Test
    void guestsCalculateAndSearchButStoreNothingOnTheServer() {
        MvcTestResult me = mvc.get().uri("/api/me").exchange();
        assertThat(me).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"loginEnabled": true, "id": null, "name": null}
                """);
        // The token cookie for writing requests, also for guests.
        assertThat(me.getResponse().getHeader(HttpHeaders.SET_COOKIE)).startsWith("XSRF-TOKEN=");
        MvcTestResult list = mvc.get().uri("/api/characters").exchange();
        assertThat(list).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(list.getRequest().getSession(false)).as("no session for a refused request").isNull();
        assertThat(post("/api/characters", "{}")).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(post("/api/sheet", "{}")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(mvc.get().uri("/api/content/search?type=RACE&query=elf")).hasStatusOk();
        // The pages of the frontend are open to everyone; a reload of one gets the app.
        assertThat(mvc.get().uri("/characters/new")).hasForwardedUrl("/index.html");
        assertThat(mvc.get().uri("/api/pdf")).hasStatusOk();
    }

    @Test
    void theLoginStartsAtDiscordAndAsksForTheUserOnly() {
        String discord = mvc.get().uri("/oauth2/authorization/discord").exchange().getResponse().getRedirectedUrl();

        assertThat(discord).startsWith("https://discord.com/oauth2/authorize?")
                .contains("client_id=test-client", "scope=identify",
                        "redirect_uri=http://localhost/login/oauth2/code/discord");
        // Cancelled at Discord: back to the start page, which says so.
        assertThat(mvc.get().uri("/login/oauth2/code/discord?error=access_denied&state=unknown"))
                .hasStatus(HttpStatus.FOUND).hasRedirectedUrl("/?login=failed");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void aFailedLoginCannotFakeEntriesOfTheLog(CapturedOutput log) {
        MvcTestResult start = mvc.get().uri("/oauth2/authorization/discord").exchange();
        String state = UriComponentsBuilder.fromUriString(start.getResponse().getRedirectedUrl()).build(true)
                .getQueryParams().getFirst("state");

        assertThat(mvc.get().uri("/login/oauth2/code/discord").session((MockHttpSession) start.getRequest()
                .getSession()).param("error", "x").param("error_description", "nice try\nFORGED")
                .param("state", UriUtils.decode(state, StandardCharsets.UTF_8))).hasRedirectedUrl("/?login=failed");

        assertThat(log).contains("nice try FORGED");
    }

    @Test
    void aFinishedLoginLastsAGameEvening() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();

        LoginConfig.finishedLogin().onAuthenticationSuccess(request, response, null);

        assertThat(request.getSession().getMaxInactiveInterval()).isEqualTo(12 * 60 * 60);
        assertThat(response.getRedirectedUrl()).isEqualTo("/");
    }

    @Test
    void anAccountHoldsAHundredCharacters() {
        String first = post("/api/characters", "{}", CAROL).getResponse().getHeader(HttpHeaders.LOCATION);
        for (int i = 1; i < 100; i++) {
            assertThat(post("/api/characters", "{}", CAROL)).hasStatus(HttpStatus.CREATED);
        }

        assertThat(post("/api/characters", "{}", CAROL)).hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.delete().uri(first).with(CAROL).with(csrfToken())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(post("/api/characters", "{}", CAROL)).as("after deleting one").hasStatus(HttpStatus.CREATED);
    }

    @Test
    void theLimitHoldsForRequestsAtTheSameTime() throws Exception {
        Callable<Integer> request = () -> post("/api/characters", "{}", DAVE).getResponse().getStatus();

        List<Integer> answers = new ArrayList<>();
        try (var threads = Executors.newFixedThreadPool(20)) {
            for (var answer : threads.invokeAll(Collections.nCopies(120, request))) {
                answers.add(answer.get());
            }
        }

        assertThat(Collections.frequency(answers, 201)).isEqualTo(100);
    }

    @Test
    void playersSeeOnlyTheirOwnCharacters() {
        String thorn = post("/api/characters", "{\"name\": \"Thorn\"}", ALICE).getResponse()
                .getHeader(HttpHeaders.LOCATION);

        assertThat(mvc.get().uri("/api/characters").with(ALICE)).bodyJson().extractingPath("$[*].name").asArray()
                .containsExactly("Thorn");
        assertThat(mvc.get().uri("/api/characters").with(BOB)).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(mvc.get().uri(thorn).with(BOB)).hasStatus(HttpStatus.NOT_FOUND);
        String version = mvc.get().uri(thorn).with(ALICE).exchange().getResponse().getHeader("Character-Version");
        assertThat(mvc.put().uri(thorn).with(BOB).with(csrfToken()).header("Character-Version", version)
                .header("Character-Tab", "tab").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"Stolen\"}")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri(thorn).with(BOB).with(csrfToken())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri(thorn + "/pdf").with(BOB)).hasStatus(HttpStatus.NOT_FOUND);
        // Her own draft cannot be calculated yet, but she gets that far.
        assertThat(mvc.get().uri(thorn + "/pdf").with(ALICE)).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(mvc.get().uri(thorn).with(ALICE)).hasStatusOk().bodyJson().extractingPath("$.name")
                .isEqualTo("Thorn");
    }

    @Test
    void showsTheDiscordNameAndLogsOutWithTheCsrfTokenOnly() {
        assertThat(mvc.get().uri("/api/me").with(ALICE)).bodyJson().extractingPath("$.name")
                .isEqualTo("Alice the Bold");
        assertThat(mvc.get().uri("/api/me").with(BOB)).bodyJson().extractingPath("$.name").isEqualTo("bob");
        assertThat(mvc.get().uri("/api/me").with(BOB)).bodyJson().extractingPath("$.id").as("names are not unique")
                .isEqualTo("discord:1002");
        assertThat(mvc.post().uri("/logout").with(ALICE)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.post().uri("/logout").with(ALICE).with(csrfToken())).hasStatus(HttpStatus.OK);
    }

    private MvcTestResult post(String uri, String body, RequestPostProcessor... player) {
        var request = mvc.post().uri(uri).with(csrfToken()).contentType(MediaType.APPLICATION_JSON).content(body);
        for (RequestPostProcessor processor : player) {
            request = request.with(processor);
        }
        return request.exchange();
    }

    /**
     * What the frontend does: the token from the cookie that /api/me hands out, echoed as a header. Spring's csrf()
     * would replace the token repository of the shared filter for good, and no test after it would see the cookie.
     */
    private RequestPostProcessor csrfToken() {
        String cookie = mvc.get().uri("/api/me").exchange().getResponse().getHeader(HttpHeaders.SET_COOKIE);
        String token = cookie.substring("XSRF-TOKEN=".length(), cookie.indexOf(';'));
        return request -> {
            request.setCookies(new Cookie("XSRF-TOKEN", token));
            request.addHeader("X-XSRF-TOKEN", token);
            return request;
        };
    }

    /** As Discord describes a user; the display name is null for those who never set one. */
    private static RequestPostProcessor player(String id, String username, String displayName) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("id", id);
        attributes.put("username", username);
        attributes.put("global_name", displayName);
        return oauth2Login().oauth2User(
                new DefaultOAuth2User(AuthorityUtils.createAuthorityList("OAUTH2_USER"), attributes, "id"));
    }
}
