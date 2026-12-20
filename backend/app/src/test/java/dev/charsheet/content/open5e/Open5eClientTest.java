package dev.charsheet.content.open5e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

class Open5eClientTest {

    private static final String BASE = "https://open5e.test/v2";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final Open5eClient client = new Open5eClient(builder, BASE);

    @Test
    void followsPagesKeepsOnlyTheSrdAndIdentifiesItself() {
        server.expect(requestTo(BASE + "/spells/?document__key=srd-2014&limit=500"))
                .andExpect(header(HttpHeaders.USER_AGENT, "dnd5e-charsheet/0.1 (portfolio project)"))
                .andRespond(json("""
                        {"next": "%s/spells/?document__key=srd-2014&limit=500&page=2", "results": [
                          {"key": "srd_bless", "document": {"key": "srd-2014"}},
                          {"key": "kp_hex_burst", "document": {"key": "kp"}}]}
                        """.formatted(BASE)));
        server.expect(requestTo(BASE + "/spells/?document__key=srd-2014&limit=500&page=2"))
                .andRespond(json("""
                        {"next": null, "results": [{"key": "srd_light", "document": {"key": "srd-2014"}}]}
                        """));

        assertThat(client.fetchAll("spells")).extracting(node -> node.path("key").asString())
                .containsExactly("srd_bless", "srd_light");
        server.verify();
    }

    @Test
    void refusesToFollowLinksToOtherHosts() {
        server.expect(requestTo(BASE + "/spells/?document__key=srd-2014&limit=500"))
                .andRespond(json("""
                        {"next": "https://elsewhere.test/steal", "results": []}
                        """));

        assertThatIllegalStateException().isThrownBy(() -> client.fetchAll("spells"))
                .withMessageContaining("elsewhere.test");
    }

    private static ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }
}
