package io.github.pati97084.inventory.http;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An HTTP response whose body is serialized as JSON. A {@code null} body sends no content.
 */
public record Response(int status, Object body, Map<String, String> headers) {

    public Response {
        headers = Map.copyOf(headers);
    }

    public static Response ok(Object body) {
        return new Response(200, body, Map.of());
    }

    public static Response created(Object body, String location) {
        return new Response(201, body, Map.of("Location", location));
    }

    public static Response noContent() {
        return new Response(204, null, Map.of());
    }

    public static Response error(int status, String message) {
        return error(status, message, List.of());
    }

    public static Response error(int status, String message, List<String> details) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("error", message);
        if (!details.isEmpty()) {
            body.put("details", details);
        }
        return new Response(status, body, Map.of());
    }

    public Response withHeader(String name, String value) {
        Map<String, String> merged = new LinkedHashMap<>(headers);
        merged.put(name, value);
        return new Response(status, body, merged);
    }
}
