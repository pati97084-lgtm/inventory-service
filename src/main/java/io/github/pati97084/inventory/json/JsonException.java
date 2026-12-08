package io.github.pati97084.inventory.json;

/**
 * Thrown for malformed JSON input or values that cannot be serialized.
 */
public class JsonException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public JsonException(String message) {
        super(message);
    }

    public JsonException(String message, Throwable cause) {
        super(message, cause);
    }
}
