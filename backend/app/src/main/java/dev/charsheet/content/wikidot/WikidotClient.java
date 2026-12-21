package dev.charsheet.content.wikidot;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Reads pages of dnd5e.wikidot.com, at most one per second (ADR 15). */
@Component
@ConditionalOnProperty(name = "content.wikidot.enabled", havingValue = "true")
class WikidotClient {

    private static final String USER_AGENT = "dnd5e-charsheet/0.1 (portfolio project)";
    private static final long PAUSE_NANOS = Duration.ofSeconds(1).toNanos();

    private final RestClient restClient;
    private long nextRequest = System.nanoTime();

    @Autowired
    WikidotClient(@Value("${content.wikidot.base-url}") String baseUrl) {
        this(RestClient.builder().requestFactory(requestFactory()), baseUrl);
    }

    WikidotClient(RestClient.Builder builder, String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT).build();
    }

    /** The content of a page such as "spell:hex", without the site around it; empty if there is no such page. */
    synchronized Optional<String> page(String path) {
        waitForTurn();
        try {
            String html = restClient.get().uri("/{path}", path).retrieve().body(String.class);
            Element content = Jsoup.parse(html == null ? "" : html).getElementById("page-content");
            if (content == null) {
                throw new WikidotException("The Wikidot page " + path + " has no content; has the site changed?");
            }
            return Optional.of(content.html());
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new WikidotException("The Wikidot page " + path + " could not be read: " + e.getMessage(), e);
        } finally {
            nextRequest = System.nanoTime() + PAUSE_NANOS;
        }
    }

    private void waitForTurn() {
        long wait = nextRequest - System.nanoTime();
        if (wait <= 0) {
            return;
        }
        try {
            TimeUnit.NANOSECONDS.sleep(wait);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WikidotException("Interrupted while waiting to ask Wikidot", e);
        }
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        return factory;
    }
}
