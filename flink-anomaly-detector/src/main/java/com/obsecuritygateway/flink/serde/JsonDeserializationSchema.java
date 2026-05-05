package com.obsecuritygateway.flink.serde;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.flink.api.common.serialization.DeserializationSchema;
import org.apache.flink.api.common.typeinfo.TypeInformation;

import java.io.IOException;

public class JsonDeserializationSchema<T> implements DeserializationSchema<T> {

    private static final long serialVersionUID = 1L;

    private final Class<T> targetType;
    private transient ObjectMapper objectMapper;

    public JsonDeserializationSchema(Class<T> targetType) {
        this.targetType = targetType;
    }

    @Override
    public T deserialize(byte[] message) throws IOException {
        if (hasUtf8Bom(message)) {
            byte[] cleanMessage = new byte[message.length - 3];
            System.arraycopy(message, 3, cleanMessage, 0, cleanMessage.length);
            return mapper().readValue(cleanMessage, targetType);
        }
        return mapper().readValue(message, targetType);
    }

    @Override
    public boolean isEndOfStream(T nextElement) {
        return false;
    }

    @Override
    public TypeInformation<T> getProducedType() {
        return TypeInformation.of(targetType);
    }

    private ObjectMapper mapper() {
        if (objectMapper == null) {
            objectMapper = JsonMapper.create();
        }
        return objectMapper;
    }

    private boolean hasUtf8Bom(byte[] message) {
        return message != null
                && message.length >= 3
                && (message[0] & 0xFF) == 0xEF
                && (message[1] & 0xFF) == 0xBB
                && (message[2] & 0xFF) == 0xBF;
    }
}
