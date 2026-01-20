package com.kv.router;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Profile("lb")
@RestController
@RequestMapping("/kv")
public class KvLoadBalancerController {

    private final KvForwardService forwardService;

    public KvLoadBalancerController(KvForwardService forwardService) {
        this.forwardService = forwardService;
    }

    @GetMapping({"", "/"})
    public ResponseEntity<String> getAll() {
        return forwardService.forwardGetAll();
    }

    @GetMapping("/{key}")
    public ResponseEntity<String> get(@PathVariable String key) {
        return forwardService.forwardGet(key);
    }

    @PutMapping("/{key}")
    public ResponseEntity<String> put(
            @PathVariable String key,
            @RequestBody String value,
            @RequestHeader(value = "version", required = false) Long version
    ) {
        return forwardService.forwardPut(key, value, version);
    }

    @PatchMapping("/{key}")
    public ResponseEntity<String> patch(
            @PathVariable String key,
            @RequestBody String delta,
            @RequestHeader(value = "version", required = false) Long version
    ) {
        return forwardService.forwardPatch(key, delta, version);
    }
}
