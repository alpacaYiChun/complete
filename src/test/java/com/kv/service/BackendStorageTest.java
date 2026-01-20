package com.kv.service;

import com.kv.service.BackendStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

class BackendStorageTest {

    private BackendStorage storage;
    private ObjectMapper mapper;

    @BeforeEach
    void setup() {
        storage = new BackendStorage();
        mapper = new ObjectMapper();
    }

    @Test
    void setValue_newKey_expectedVersionZero_shouldCreateVersion1() throws Exception {
        String result = storage.setValue("k1", "v1", 0);

        assertNotNull(result);

        JsonNode node = mapper.readTree(result);
        assertEquals(1L, node.get("version").asLong());
        assertEquals("v1", node.get("value").asText());
    }

    @Test
    void setValue_existingKey_expectedVersionMismatch_shouldReturnNullAndNotUpdate() throws Exception {
        // create initial
        String r1 = storage.setValue("k1", "v1", 0);
        assertNotNull(r1);

        // mismatch: expectedVersion=999, oldVersion=1
        String r2 = storage.setValue("k1", "v2", 999);
        assertNull(r2);

        // verify still old value/version
        String stored = storage.getValue("k1");
        assertNotNull(stored);

        JsonNode node = mapper.readTree(stored);
        assertEquals(1L, node.get("version").asLong());
        assertEquals("v1", node.get("value").asText());
    }

    @Test
    void setValue_existingKey_expectedVersionMatch_shouldUpdateAndIncrementVersion() throws Exception {
        String r1 = storage.setValue("k1", "v1", 0);
        assertNotNull(r1);

        JsonNode node1 = mapper.readTree(r1);
        assertEquals(1L, node1.get("version").asLong());

        // expectedVersion matches oldVersion=1
        String r2 = storage.setValue("k1", "v2", 1);
        assertNotNull(r2);

        JsonNode node2 = mapper.readTree(r2);
        assertEquals(2L, node2.get("version").asLong());
        assertEquals("v2", node2.get("value").asText());
    }

    @Test
    void getValue_missingKey_shouldReturnNull() {
        assertNull(storage.getValue("missing"));
    }

    @Test
    void getValue_existingKey_shouldReturnJsonWithVersionAndValue() throws Exception {
        storage.setValue("k1", "hello", 0);

        String stored = storage.getValue("k1");
        assertNotNull(stored);

        JsonNode node = mapper.readTree(stored);
        assertEquals(1L, node.get("version").asLong());
        assertEquals("hello", node.get("value").asText());
    }

    @Test
    void patchValue_keyNotExists_shouldCreateVersion1AndStoreDeltaAsValue() throws Exception {
        String delta = "{\"a\":1}";
        String result = storage.patchValue("k1", delta, 0);

        assertNotNull(result);

        JsonNode outer = mapper.readTree(result);
        assertEquals(1L, outer.get("version").asLong());

        // Stored "value" is a JSON string like {"a":1}
        JsonNode valueNode = mapper.readTree(outer.get("value").asText());
        assertEquals(1, valueNode.get("a").asInt());
    }

    @Test
    void patchValue_existingKey_jsonOverlay_shouldShallowMergeAndIncrementVersion() throws Exception {
        // initial value is JSON string
        storage.setValue("k1", "{\"a\":1,\"b\":2}", 0);

        // old version should be 1
        String delta = "{\"b\":3,\"c\":4}";
        String result = storage.patchValue("k1", delta, 1);

        assertNotNull(result);

        JsonNode outer = mapper.readTree(result);
        assertEquals(2L, outer.get("version").asLong());

        // merged JSON is inside "value" string
        JsonNode merged = mapper.readTree(outer.get("value").asText());

        assertEquals(1, merged.get("a").asInt());
        assertEquals(3, merged.get("b").asInt()); // overridden
        assertEquals(4, merged.get("c").asInt()); // added
    }

    @Test
    void patchValue_expectedVersionMismatch_shouldReturnNullAndNotUpdate() throws Exception {
        storage.setValue("k1", "{\"a\":1}", 0);

        // expectedVersion mismatch (old is 1)
        String result = storage.patchValue("k1", "{\"b\":2}", 999);
        assertNull(result);

        // ensure original unchanged
        String stored = storage.getValue("k1");
        JsonNode outer = mapper.readTree(stored);
        assertEquals(1L, outer.get("version").asLong());
        assertEquals("{\"a\":1}", outer.get("value").asText());
    }

    @Test
    void patchValue_whenOldValueIsNotJson_shouldReturnNull() throws Exception {
        // Store NON-JSON string
        storage.setValue("k1", "NOT_JSON", 0);

        // convert(originalJson="NOT_JSON", purposedJson="{...}") will fail => null
        String result = storage.patchValue("k1", "{\"x\":1}", 1);
        assertNull(result);

        // ensure version/value unchanged
        String stored = storage.getValue("k1");
        JsonNode outer = mapper.readTree(stored);
        assertEquals(1L, outer.get("version").asLong());
        assertEquals("NOT_JSON", outer.get("value").asText());
    }

    @Test
    void patchValue_invalidDeltaJson_shouldReturnNull() throws Exception {
        storage.setValue("k1", "{\"a\":1}", 0);

        // invalid JSON delta -> convert() catches exception -> null
        String result = storage.patchValue("k1", "{invalid_json", 1);
        assertNull(result);

        // ensure unchanged
        String stored = storage.getValue("k1");
        JsonNode outer = mapper.readTree(stored);
        assertEquals(1L, outer.get("version").asLong());
        assertEquals("{\"a\":1}", outer.get("value").asText());
    }
}
