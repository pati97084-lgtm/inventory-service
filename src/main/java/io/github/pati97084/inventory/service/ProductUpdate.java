package io.github.pati97084.inventory.service;

import java.math.BigDecimal;

/**
 * Partial update of a product's details. {@code null} fields are left unchanged.
 * SKU and quantity are not updatable here: SKUs are permanent and stock changes
 * go through {@link InventoryService#adjustStock} so they are audited.
 */
public record ProductUpdate(String name, Integer reorderLevel, BigDecimal unitPrice) {

    public boolean isEmpty() {
        return name == null && reorderLevel == null && unitPrice == null;
    }
}
