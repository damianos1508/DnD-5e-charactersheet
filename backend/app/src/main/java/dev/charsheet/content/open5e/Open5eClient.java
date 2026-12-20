package dev.charsheet.content.open5e;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Reads the Open5e API v2, restricted to the SRD 5.1. */
@Component
class Open5eClient {

    static final String DOCUMENT = "srd-2014";
    private static final String USER_AGENT = "dnd5e-charsheet/0.1 (portfolio project)";
    private static final Logger LOG = LoggerFactory.getLogger(Open5eClient.class);

    private final RestClient restClient;
    private final String baseUrl;

    @Autowired
    Open5eClient(@Value("${content.open5e.base-url}") String baseUrl) {
        this(RestClient.builder().requestFactory(requestFactory()), baseUrl);
    }

    Open5eClient(RestClient.Builder builder, String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT).build();
        this.baseUrl = baseUrl;
    }

    /** All entries of an endpoint such as "spells", following the pages. Entries of other documents are dropped. */
    List<JsonNode> fetchAll(String endpoint) {
        List<JsonNode> entries = new ArrayList<>();
        JsonNode page = restClient.get().uri("/{endpoint}/?document__key={document}&limit=500", endpoint, DOCUMENT)
                .retrieve().body(JsonNode.class);
        while (page != null) {
            for (JsonNode entry : page.path("results")) {
                if (DOCUMENT.equals(entry.path("document").path("key").asString())) {
                    entries.add(entry);
                } else {
                    LOG.warn("Ignoring Open5e {} entry {} from another document", endpoint, entry.path("key"));
                }
            }
            page = nextPage(page.path("next"));
        }
        return entries;
    }

    private JsonNode nextPage(JsonNode next) {
        if (!next.isString()) {
            return null;
        }
        // The link comes from outside, so it must not lead the client to another host.
        if (!next.asString().startsWith(baseUrl)) {
            throw new IllegalStateException("Open5e sent a next page outside " + baseUrl + ": " + next.asString());
        }
        return restClient.get().uri(URI.create(next.asString())).retrieve().body(JsonNode.class);
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(60));
        return factory;
    }
}
