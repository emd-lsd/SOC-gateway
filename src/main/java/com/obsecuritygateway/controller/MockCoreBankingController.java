package com.obsecuritygateway.controller;

import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/mock-core")
public class MockCoreBankingController {

    @GetMapping(value = { "", "/", "/**" }, produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<Map<String, Object>> get(ServerHttpRequest request) {
        return Mono.just(response("GET", resolvePath(request), null));
    }

    @PostMapping(value = { "", "/", "/**" }, produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<Map<String, Object>> post(
            ServerHttpRequest request,
            @RequestBody(required = false) Mono<Map<String, Object>> body
    ) {
        return body.defaultIfEmpty(Map.of())
                .map(payload -> response("POST", resolvePath(request), payload));
    }

    private String resolvePath(ServerHttpRequest request) {
        String path = request.getPath().pathWithinApplication().value();
        return path.replaceFirst("^/mock-core/?", "");
    }

    private Map<String, Object> response(String method, String path, Object body) {
        return Map.of(
                "service", "mock-core-banking",
                "method", method,
                "path", path == null ? "" : path,
                "body", body == null ? Map.of() : body,
                "timestamp", Instant.now().toString()
        );
    }
}
