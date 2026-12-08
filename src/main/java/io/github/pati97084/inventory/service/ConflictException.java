package io.github.pati97084.inventory.service;

/**
 * The request conflicts with existing data, for example a duplicate SKU.
 */
public class ConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }
}
