package io.github.pati97084.inventory.service;

import java.math.BigDecimal;

/**
 * Data needed to create a product. Values are validated by {@link InventoryService}.
 */
public record NewProduct(String sku, String name, int quantity, int reorderLevel, BigDecimal unitPrice) {
}
