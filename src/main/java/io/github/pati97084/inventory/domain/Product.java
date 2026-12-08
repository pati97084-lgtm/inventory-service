package io.github.pati97084.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * A stocked product. Instances are immutable; changes produce a new copy.
 *
 * @param id assigned by the repository; {@code 0} for a product that has not been saved yet
 * @param reorderLevel when {@code quantity} drops to this level or below, the product needs reordering
 */
public record Product(
        long id,
        String sku,
        String name,
        int quantity,
        int reorderLevel,
        BigDecimal unitPrice,
        Instant createdAt,
        Instant updatedAt) {

    public Product {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(unitPrice, "unitPrice");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(updatedAt, "updatedAt");
        if (quantity < 0) {
            throw new IllegalArgumentException("quantity must not be negative");
        }
    }

    public boolean needsReorder() {
        return quantity <= reorderLevel;
    }

    public BigDecimal stockValue() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public Product withId(long newId) {
        return new Product(newId, sku, name, quantity, reorderLevel, unitPrice, createdAt, updatedAt);
    }

    public Product withQuantity(int newQuantity, Instant now) {
        return new Product(id, sku, name, newQuantity, reorderLevel, unitPrice, createdAt, now);
    }

    public Product withDetails(String newName, int newReorderLevel, BigDecimal newUnitPrice, Instant now) {
        return new Product(id, sku, newName, quantity, newReorderLevel, newUnitPrice, createdAt, now);
    }
}
