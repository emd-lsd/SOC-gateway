package com.obsecuritygateway.flink.serde;

import com.obsecuritygateway.flink.model.RawApiLogEvent;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RawApiLogSerdeTest {

    @Test
    void deserializerAcceptsUtf8Bom() throws Exception {
        String json = """
                {"event_id":"event-1","timestamp":"2026-05-05T12:00:00Z","tpp_id":"client_A","http_method":"GET","endpoint":"/api/v1/accounts/1","response_status":200}
                """;
        byte[] payload = json.getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[payload.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(payload, 0, withBom, 3, payload.length);

        RawApiLogEvent event = new JsonDeserializationSchema<>(RawApiLogEvent.class).deserialize(withBom);

        assertEquals("event-1", event.getEventId());
        assertEquals("client_A", event.getTppId());
        assertEquals("/api/v1/accounts/1", event.getEndpoint());
    }
}
