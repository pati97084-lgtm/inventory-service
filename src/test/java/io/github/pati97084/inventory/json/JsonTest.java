package io.github.pati97084.inventory.json;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsonTest {

    record Point(int x, int y, String label) {
    }

    @Test
    void parsesNestedStructures() {
        Object parsed = Json.parse("""
                { "name": "Widget", "tags": ["a", "b"], "price": 19.99,
                  "active": true, "parent": null, "dims": { "w": 2, "h": -1.5e2 } }
                """);

        Map<?, ?> object = (Map<?, ?>) parsed;
        assertEquals("Widget", object.get("name"));
        assertEquals(List.of("a", "b"), object.get("tags"));
        assertEquals(new BigDecimal("19.99"), object.get("price"));
        assertEquals(Boolean.TRUE, object.get("active"));
        assertTrue(object.containsKey("parent"));
        assertNull(object.get("parent"));
        Map<?, ?> dims = (Map<?, ?>) object.get("dims");
        assertEquals(0, new BigDecimal("-150").compareTo((BigDecimal) dims.get("h")));
    }

    @Test
    void decodesStringEscapes() {
        assertEquals("quote\" slash\\ tab\t é \u00e9 /", Json.parse("\"quote\\\" slash\\\\ tab\\t é \\u00e9 \\/\""));
    }

    @Test
    void keepsObjectKeyOrder() {
        Map<?, ?> object = (Map<?, ?>) Json.parse("{\"z\":1,\"a\":2,\"m\":3}");

        assertEquals(List.of("z", "a", "m"), List.copyOf(object.keySet()));
    }

    @Test
    void writesMapsListsAndScalars() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", 7L);
        value.put("price", new BigDecimal("4.50"));
        value.put("tags", List.of("x", "y"));
        value.put("note", "line\nbreak \"quoted\"");
        value.put("missing", null);
        value.put("ok", true);

        assertEquals("{\"id\":7,\"price\":4.50,\"tags\":[\"x\",\"y\"],"
                + "\"note\":\"line\\nbreak \\\"quoted\\\"\",\"missing\":null,\"ok\":true}", Json.stringify(value));
    }

    @Test
    void writesRecordsAndTimeValues() {
        assertEquals("{\"x\":1,\"y\":2,\"label\":\"p\"}", Json.stringify(new Point(1, 2, "p")));
        assertEquals("\"2026-12-01T10:00:00Z\"", Json.stringify(Instant.parse("2026-12-01T10:00:00Z")));
    }

    @Test
    void escapesControlCharacters() {
        assertEquals("\"\\u0001\"", Json.stringify("\u0001"));
    }

    @Test
    void roundTrips() {
        String json = "{\"a\":[1,2,{\"b\":\"c\"}],\"d\":false,\"e\":null}";

        assertEquals(json, Json.stringify(Json.parse(json)));
    }

    @Test
    void rejectsMalformedInput() {
        for (String bad : List.of("", "{", "{\"a\":}", "[1,]", "{\"a\" 1}", "01", "1.", "-", "\"abc",
                "tru", "{\"a\":1}x", "{a:1}", "\"bad \\x escape\"", "{\"a\":1,\"a\":2}")) {
            assertThrows(JsonException.class, () -> Json.parse(bad));
        }
    }

    @Test
    void rejectsExcessiveNesting() {
        char[] brackets = new char[1000];
        Arrays.fill(brackets, '[');

        JsonException error = assertThrows(JsonException.class, () -> Json.parse(new String(brackets)));

        assertTrue(error.getMessage().contains("nesting"));
    }

    @Test
    void refusesToWriteNaN() {
        assertThrows(JsonException.class, () -> Json.stringify(Double.NaN));
    }
}
