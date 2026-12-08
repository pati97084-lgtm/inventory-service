package io.github.pati97084.inventory.service;

import java.util.List;

/**
 * The request is well-formed but contains invalid values. Carries every problem
 * found, not just the first, so clients can fix them all at once.
 */
public class ValidationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    @SuppressWarnings("serial") // always an immutable List.copyOf, which is serializable
    private final List<String> errors;

    public ValidationException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = List.copyOf(errors);
    }

    public ValidationException(String error) {
        this(List.of(error));
    }

    public List<String> errors() {
        return errors;
    }
}
