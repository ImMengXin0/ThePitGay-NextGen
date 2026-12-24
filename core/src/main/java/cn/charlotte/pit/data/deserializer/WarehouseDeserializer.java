package cn.charlotte.pit.data.deserializer;

import cn.charlotte.pit.data.sub.PlayerWarehouse;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

/**
 * @Author: Araykal
 * @Date: 2025/6/21
 */
public class WarehouseDeserializer extends JsonDeserializer<PlayerWarehouse> {

    @Override
    public PlayerWarehouse deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        try {
            JsonNode node = p.getCodec().readTree(p);
            if (!node.has("content") || !node.get("content").isTextual()) {
                throw new IllegalArgumentException("Expected a content string");
            }
            return PlayerWarehouse.deserialization(node.get("content").textValue());
        } catch (RuntimeException e) {
            throw JsonMappingException.from(p, "Invalid stored warehouse", e);
        }
    }
}
