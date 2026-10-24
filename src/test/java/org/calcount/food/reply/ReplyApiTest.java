package org.calcount.food.reply;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.calcount.food.ApiClient;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

@IntegrationTest
class ReplyApiTest {

    @Value("${local.server.port}")
    int port;

    ApiClient api;

    @BeforeEach
    void client() {
        api = new ApiClient(port);
    }

    @Test
    void aReplyIsUnsentUntilMarked() {
        UUID id = UUID.randomUUID();
        var before = api.get("/replies/" + id);

        assertThat(before.status()).isEqualTo(200);
        assertThat(before.json().get("sent").asBoolean()).isFalse();
        assertThat(before.json().get("sentAt").isNull()).isTrue();

        assertThat(api.put("/replies/" + id, "").status()).isEqualTo(204);

        var after = api.get("/replies/" + id).json();
        assertThat(after.get("sent").asBoolean()).isTrue();
        assertThat(after.get("requestId").asString()).isEqualTo(id.toString());
        assertThat(after.get("sentAt").asString()).isNotBlank();
    }

    @Test
    void markingTwiceKeepsTheFirstTime() {
        UUID id = UUID.randomUUID();
        api.put("/replies/" + id, "");
        String first = api.get("/replies/" + id).json().get("sentAt").asString();

        assertThat(api.put("/replies/" + id, "").status()).isEqualTo(204);
        assertThat(api.get("/replies/" + id).json().get("sentAt").asString()).isEqualTo(first);
    }

    @Test
    void aMalformedIdIsABadRequest() {
        assertThat(api.get("/replies/not-a-uuid").status()).isEqualTo(400);
    }
}
