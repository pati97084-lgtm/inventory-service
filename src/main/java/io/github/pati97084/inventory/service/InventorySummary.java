package io.github.pati97084.inventory.service;

import java.math.BigDecimal;

/**
 * Totals across the whole inventory.
 */
public record InventorySummary(int productCount, long totalUnits, BigDecimal totalStockValue, int lowStockCount) {
}
