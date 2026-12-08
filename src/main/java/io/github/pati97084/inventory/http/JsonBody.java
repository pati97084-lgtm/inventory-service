package io.github.pati97084.inventory.http;

import io.github.pati97084.inventory.json.Json;
import io.github.pati97084.inventory.json.JsonException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Typed access to the fields of a JSON object request body. Absent fields and
 * explicit {@code null}s are both treated as "not provided"; a value of the
 * wrong type is a 400 Bad Request.
 */
public final class JsonBody {

    private final Map<String, Object> fields;

    private JsonBody(Map<String, Object> fields) {
        this.fields = fields;
    }

    public static JsonBody parse(String text) {
        if (text == null || text.isBlank()) {
            throw HttpException.badRequest("Request body is required");
        }
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (JsonException e) {
            throw HttpException.badRequest("Malformed JSON: " + e.getMessage());
        }
        if (!(parsed instanceof Map<?, ?> map)) {
            throw HttpException.badRequest("Request body must be a JSON object");
        }
        Map<String, Object> fields = new LinkedHashMap<>();
        map.forEach((key, value) -> fields.put((String) key, value));
        return new JsonBody(fields);
    }

    public boolean has(String name) {
        return fields.get(name) != null;
    }

    public Optional<String> string(String name) {
        Object value = fields.get(name);
        if (value == null) {
            return Optional.empty();
        }
        if (!(value instanceof String s)) {
            throw HttpException.badRequest("Field '" + name + "' must be a string");
        }
        return Optional.of(s);
    }

    public Optional<BigDecimal> decimal(String name) {
        Object value = fields.get(name);
        if (value == null) {
            return Optional.empty();
        }
        if (!(value instanceof BigDecimal number)) {
            throw HttpException.badRequest("Field '" + name + "' must be a number");
        }
        return Optional.of(number);
    }

    public Optional<Integer> integer(String name) {
        return decimal(name).map(number -> {
            try {
                return number.intValueExact();
            } catch (ArithmeticException e) {
                throw HttpException.badRequest("Field '" + name + "' must be a whole number");
            }
        });
    }
}
