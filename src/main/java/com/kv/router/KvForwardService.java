package com.kv.router;

import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@Service
public class KvForwardService {

    private final KvNodesConfig nodesConfig;
    private final KeyHashRouter router;
    private final RestClient restClient;

    public KvForwardService(KvNodesConfig nodesConfig, KeyHashRouter router) {
        this.nodesConfig = nodesConfig;
        this.router = router;
        this.restClient = RestClient.create();
    }

    public String resolveNodeBaseUrl(String key) {
        List<String> nodes = nodesConfig.getNodes();
        if (nodes == null || nodes.isEmpty()) {
            throw new IllegalStateException("No kv.nodes configured for load balancer");
        }
        int idx = router.pickNodeIndex(key, nodes.size());
        return nodes.get(idx);
    }

    public ResponseEntity<String> forwardGet(String key) {
        String url = resolveNodeBaseUrl(key) + "/kv/" + key;
        try {
            ResponseEntity<String> downstream = restClient.get()
                    .uri(url)
                    .retrieve()
                    .toEntity(String.class);
            return sanitize(downstream);
        } catch (HttpStatusCodeException ex) {
            return ResponseEntity.status(ex.getStatusCode())
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(ex.getResponseBodyAsString());
        }
    }

    public ResponseEntity<String> forwardGetAll() {
        var allResponses = new ArrayList<String>();

        for (var node : nodesConfig.getNodes()) {
            String base = node.endsWith("/") ? node.substring(0, node.length() - 1) : node;
            String url = base + "/kv";

            try {
                ResponseEntity<String> downstream = restClient.get()
                        .uri(url)
                        .retrieve()
                        .toEntity(String.class);

                String body = downstream.getBody();
                if (body == null || body.isBlank()) {
                    continue;
                }

                allResponses.add(body);

            } catch (Exception e) {
                return ResponseEntity.status(500).body("Failed to call " + url + " : " + e.getMessage());
            }
        }

        var merged = new java.util.HashSet<String>();
        for (var resp : allResponses) {
            for (var k : resp.split(",")) {
                if (!k.isBlank()) merged.add(k.trim());
            }
        }

        return ResponseEntity.ok(String.join(",", merged));
    }


    public ResponseEntity<String> forwardPut(String key, String value, Long versionHeader) {
        String url = resolveNodeBaseUrl(key) + "/kv/" + key;

        try {
            RestClient.RequestBodySpec req = restClient.put()
                    .uri(url)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(value);

            if (versionHeader != null) {
                req.header("version", versionHeader.toString());
            }

            ResponseEntity<String> downstream = req.retrieve().toEntity(String.class);
            return sanitize(downstream);
        } catch (HttpStatusCodeException ex) {
            return ResponseEntity.status(ex.getStatusCode())
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(ex.getResponseBodyAsString());
        }
    }


    public ResponseEntity<String> forwardPatch(String key, String delta, Long versionHeader) {
        String url = resolveNodeBaseUrl(key) + "/kv/" + key;

        try {
            RestClient.RequestBodySpec req = restClient.patch()
                    .uri(url)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(delta);

            if (versionHeader != null) {
                req.header("version", versionHeader.toString());
            }

            ResponseEntity<String> downstream = req.retrieve().toEntity(String.class);
            return sanitize(downstream);
        } catch (HttpStatusCodeException ex) {
            return ResponseEntity.status(ex.getStatusCode())
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(ex.getResponseBodyAsString());
        }
    }


    private ResponseEntity<String> sanitize(ResponseEntity<String> downstream) {
        HttpHeaders headers = new HttpHeaders();

        MediaType ct = downstream.getHeaders().getContentType();
        if (ct != null) {
            headers.setContentType(ct);
        } else {
            headers.setContentType(MediaType.TEXT_PLAIN);
        }

        return new ResponseEntity<>(downstream.getBody(), headers, downstream.getStatusCode());
    }

}
