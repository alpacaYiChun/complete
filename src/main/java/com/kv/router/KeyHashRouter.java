package com.kv.router;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

@Component
public class KeyHashRouter {

    public int pickNodeIndex(String key, int nodeCount) {
        if (nodeCount <= 0) throw new IllegalArgumentException("nodeCount must be > 0");

        CRC32 crc32 = new CRC32();
        crc32.update(key.getBytes(StandardCharsets.UTF_8));
        long hash = crc32.getValue();

        return (int) (hash % nodeCount);
    }
}
