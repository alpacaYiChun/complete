package com.kv;

import java.io.IOException;
import java.net.Authenticator;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class Hitter {

    // Change if needed
    private static final String BASE = "http://localhost:8080/kv";

    public static void main(String[] args) throws Exception {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        // Run test for N seconds
        int seconds = 20;
        AtomicBoolean stop = new AtomicBoolean(false);
        ScheduledExecutorService stopper = Executors.newSingleThreadScheduledExecutor();
        stopper.schedule(() -> stop.set(true), seconds, TimeUnit.SECONDS);

        ExecutorService pool = Executors.newFixedThreadPool(3, r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            t.setName("kv-tester-" + t.getId());
            return t;
        });

        AtomicLong versionCounter = new AtomicLong(1);
        AtomicLong a = new AtomicLong(0);
        AtomicLong b = new AtomicLong(0);
        String[] keys = new String[] {"A"};
        ConcurrentHashMap<String, Integer> hitCount = new ConcurrentHashMap<>();

        Future<?> putWorker = pool.submit(() -> runPutLoop(client, stop, versionCounter, keys,a,b, hitCount));
        Future<?> patchWorker = pool.submit(() -> runPatchLoop(client, stop, versionCounter, keys, a, b, hitCount));
        Future<?> getWorker = pool.submit(() -> runGetLoop(client, stop, keys));

        // Wait for completion
        try {
            putWorker.get();
            patchWorker.get();
            getWorker.get();
        } finally {
            stop.set(true);
            pool.shutdownNow();
            stopper.shutdownNow();
        }

        for (var kvp : hitCount.entrySet()) {
            String key = kvp.getKey();
            int count = kvp.getValue();
            System.out.println(String.format("Hit %s: %d", key, count));
        }

        log("DONE");
    }

    private static void runPutLoop(
            HttpClient client,
            AtomicBoolean stop,
            AtomicLong versionCounter,
            String[] keys,
            AtomicLong a,
            AtomicLong b,
            ConcurrentHashMap<String, Integer> hitCount) {
        int i = 0;

        int idx = ThreadLocalRandom.current().nextInt(keys.length);
        String key = keys[idx];
        while (!stop.get()) {
            long v = versionCounter.getAndIncrement();

            long va = a.incrementAndGet();
            long vb = b.incrementAndGet();

            String bodyJson = "{\"a\":" + va + ",\"b\":" + vb + "}";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(BASE + "/" + key))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString(bodyJson))
                    .build();

            sendAndLog(client, "PUT", key, v, req);

            sleepQuietly(150);
            hitCount.merge(key, 1, Integer::sum);
            i++;
        }
        log(String.format("PUT loop exit after %d", i));
    }

    private static void runPatchLoop(
            HttpClient client,
            AtomicBoolean stop,
            AtomicLong versionCounter,
            String[] keys,
            AtomicLong a,
            AtomicLong b,
            ConcurrentHashMap<String, Integer> hitCount) {
        int i = 0;

        while (!stop.get()) {
            int idx = ThreadLocalRandom.current().nextInt(keys.length);
            String key = keys[idx];

            long v = versionCounter.getAndIncrement();

            long av = a.incrementAndGet();
            long bv = b.incrementAndGet();
            String delta =  "{\"a\":" + av + ",\"b\":" + bv + "}";

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(BASE + "/" + key))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "text/plain")
                    .method("PATCH", HttpRequest.BodyPublishers.ofString(delta))
                    .build();

            sendAndLog(client, "PATCH", key, v, req);

            sleepQuietly(200);

            hitCount.merge(key, 1, Integer::sum);
            i++;
        }
        log(String.format("PATCH loop exit after %d", i));
    }

    private static void runGetLoop(HttpClient client, AtomicBoolean stop, String[] keys) {
        while (!stop.get()) {
            int idx = ThreadLocalRandom.current().nextInt(keys.length);
            String key = keys[idx];
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(BASE + "/" + key))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            sendAndLog(client, "GET", key, null, req);

            sleepQuietly(120);
        }
        log("GET loop exit");
    }

    private static void sendAndLog(HttpClient client, String method, String key, Long version, HttpRequest req) {
        Instant start = Instant.now();
        try {
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            long ms = Duration.between(start, Instant.now()).toMillis();

            // Trim long bodies for console readability
            String body = resp.body();
            if (body != null && body.length() > 200) {
                body = body.substring(0, 200) + "...";
            }

            if (version != null) {
                log(String.format("%s /%s v=%d -> %d (%dms) body=%s",
                        method, key, version, resp.statusCode(), ms, body));
            } else {
                log(String.format("%s /%s -> %d (%dms) body=%s",
                        method, key, resp.statusCode(), ms, body));
            }
        } catch (InterruptedException e) {
            log(String.format("%s /%s ERROR: %s", method, key, e));
            // If interrupted, stop quickly
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log(String.format("%s /%s ERROR: %s", method, key, e));
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            System.out.println("I cannot sleep well");
            Thread.currentThread().interrupt();
        }
    }

    private static void log(String s) {
        System.out.printf("[%s][%s] %s%n", Instant.now(), Thread.currentThread().getName(), s);
    }
}

