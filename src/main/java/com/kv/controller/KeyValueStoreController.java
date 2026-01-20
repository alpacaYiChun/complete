package com.kv.controller;

import com.kv.exception.LockException;
import com.kv.service.KeyValueStorage;
import org.springframework.boot.micrometer.observation.autoconfigure.ObservationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Profile("node")
@RestController
@RequestMapping("/kv")
public class KeyValueStoreController {
    private final KeyValueStorage keyValueStorage;
    public KeyValueStoreController(KeyValueStorage keyValueStorage) {
        this.keyValueStorage = keyValueStorage;
    }

    @GetMapping("/{key}")
    public ResponseEntity<?> get(@PathVariable String key) throws InterruptedException {
        String result = this.keyValueStorage.get(key);
        if (result == null || result.isBlank()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of(
                            "error", "NotFound",
                            "message", "Key not found",
                            "key", key
                    ));
        }

        return ResponseEntity.ok(result);
    }

    @GetMapping({"", "/"})
    public ResponseEntity<?> getAll() throws InterruptedException {
        var keys = this.keyValueStorage.getAllKeys();
        String result = String.join(",", keys);
        return ResponseEntity.ok(result);
    }

    @PatchMapping("/{key}")
    public ResponseEntity<?> patch(
            @PathVariable String key,
            @RequestHeader(value = "version", required = false) Long version,
            @RequestBody String delta
    ) throws InterruptedException {
        long v = (version == null) ? -1L : version;
        if (delta == null || delta.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                    "error", "BadRequest",
                    "message", "Request body (delta) must not be empty",
                    "key", key
            ));
        }

        try {
            String result = this.keyValueStorage.patchKey(key, delta, v);

            if (result == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                        "error", "version mismatch"
                ));
            }

            return ResponseEntity.status(HttpStatus.OK).body(Map.of("key", key, "version", v, "result", result));
        } catch (LockException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to obtain lock");
        }
    }

    @PutMapping("/{key}")
    public ResponseEntity<?> put(
            @PathVariable String key,
            @RequestBody String value,
            @RequestHeader(value = "version", required = false) Long version
    ) throws InterruptedException {
        long v = (version == null) ? -1L : version;
        if (value == null || value.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of(
                    "error", "BadRequest",
                    "message", "Request body (value) must not be empty",
                    "key", key
            ));
        }

        try {
            String result = keyValueStorage.putKey(key, value, v);
            if (result == null) {
                return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                        "error", "version mismatch"
                ));
            }

            return ResponseEntity.ok(Map.of(
                    "key", key,
                    "result", result
            ));
        } catch (LockException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to obtain lock");
        }
    }
}
