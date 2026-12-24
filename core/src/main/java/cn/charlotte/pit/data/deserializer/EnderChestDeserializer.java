package cn.charlotte.pit.data.deserializer;

import cn.charlotte.pit.data.sub.PlayerEnderChest;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

/**
 * @Author: EmptyIrony
 * @Date: 2021/1/8 18:35
 */
public class EnderChestDeserializer extends JsonDeserializer<PlayerEnderChest> {

    @Override
    public PlayerEnderChest deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        try {
            JsonNode node = p.getCodec().readTree(p);
            if (!node.has("content") || !node.get("content").isTextual()) {
                throw new IllegalArgumentException("Expected a content string");
            }
            return PlayerEnderChest.deserialization(node.get("content").textValue());
        } catch (RuntimeException e) {
            throw JsonMappingException.from(p, "Invalid stored ender chest", e);
        }
    }
}
