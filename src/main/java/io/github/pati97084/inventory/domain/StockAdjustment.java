package io.github.pati97084.inventory.domain;

import java.time.Instant;

/**
 * A recorded change to a product's stock level, kept as an audit trail.
 *
 * @param delta units added (positive) or removed (negative)
 * @param resultingQuantity stock level after the change
 */
public record StockAdjustment(long productId, int delta, String reason, int resultingQuantity, Instant timestamp) {
}
