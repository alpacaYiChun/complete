package com.kv.service;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

@Service
public final class BackendStorage {
    private HashMap<String, VersionedValue> coreStorage = new HashMap<>();
    private ObjectMapper mapper = new ObjectMapper();

    String setValue(String key, String value, long expectedVersion) {
        long oldVersion = 0;
        if (this.coreStorage.containsKey(key)) {
            oldVersion = this.coreStorage.get(key).version;
        }

        if (expectedVersion > 0 && oldVersion != expectedVersion) {
            return null;
        }

        long newVersion = oldVersion + 1;
        VersionedValue newValue = new VersionedValue(newVersion, value);
        this.coreStorage.put(key, newValue);

        return this.mapper.writeValueAsString(newValue);
    }

    String patchValue(String key, String delta, long expectedVersion) {
        long oldVersion = 0;
        String oldValue = null;
        if (this.coreStorage.containsKey(key)) {
            oldValue = this.coreStorage.get(key).value;
            oldVersion = this.coreStorage.get(key).version;
        }

        if (expectedVersion > 0 && oldVersion != expectedVersion) {
            return null;
        }

        long newVersion = oldVersion + 1;
        String newValue = convert(oldValue, delta, this.mapper);
        if (newValue != null) {
            VersionedValue newVersionedValue = new VersionedValue(newVersion, newValue);
            this.coreStorage.put(key, newVersionedValue);
            return this.mapper.writeValueAsString(newVersionedValue);
        }

        return null;
    }

    String getValue(String key) {
        if (this.coreStorage.containsKey(key)) {
            return this.mapper.writeValueAsString(this.coreStorage.get(key));
        }

        return null;
    }

    Set<String> getAllKeysSnapshot() {
        return new HashSet<>(coreStorage.keySet()); // snapshot copy
    }

    private static String convert(String originalJson, String purposedJson, ObjectMapper mapper) {
        if (StringUtils.isBlank(originalJson)) {
            return purposedJson;
        }

        if (StringUtils.isBlank(purposedJson)) {
            return originalJson;
        }

        try {
            var originalRoot = (ObjectNode)mapper.readTree(originalJson);
            var purposedRoot = (ObjectNode)mapper.readTree(purposedJson);
            var mergedNode = shallowMerge(originalRoot, purposedRoot);
            return mapper.writeValueAsString(mergedNode);
        } catch (Exception e) {
            return null;
        }
    }

    private  static ObjectNode shallowMerge(ObjectNode base, ObjectNode overlay) {
        ObjectNode result = base.deepCopy();
        result.setAll(overlay);

        return result;
    }

    private static class VersionedValue {
        private final long version;
        private final String value;

        public VersionedValue(long version, String value) {
            this.version = version;
            this.value = value;
        }

        public long getVersion() { return version; }
        public String getValue() { return value; }
    }

}
