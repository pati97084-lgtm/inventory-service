package io.github.pati97084.inventory.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pati97084.inventory.domain.Product;
import io.github.pati97084.inventory.domain.StockAdjustment;
import io.github.pati97084.inventory.repository.InMemoryProductRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InventoryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(new InMemoryProductRepository(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Product createWidget(int quantity) {
        return service.createProduct(new NewProduct("wd-100", "  Widget  ", quantity, 5, new BigDecimal("4.5")));
    }

    @Test
    void createsProductWithNormalizedValues() {
        Product product = createWidget(20);

        assertEquals(1L, product.id());
        assertEquals("WD-100", product.sku());
        assertEquals("Widget", product.name());
        assertEquals(new BigDecimal("4.50"), product.unitPrice());
        assertEquals(NOW, product.createdAt());
        assertEquals(List.of(new StockAdjustment(1, 20, "Initial stock", 20, NOW)), service.adjustmentHistory(1));
    }

    @Test
    void rejectsDuplicateSkuRegardlessOfCase() {
        createWidget(1);

        assertThrows(ConflictException.class, () -> service.createProduct(
                new NewProduct("WD-100", "Other", 0, 0, BigDecimal.ONE)));
    }

    @Test
    void reportsAllValidationErrorsAtOnce() {
        ValidationException error = assertThrows(ValidationException.class, () -> service.createProduct(
                new NewProduct("bad sku!", "", -1, -2, new BigDecimal("1.234"))));

        assertEquals(5, error.errors().size());
        assertTrue(error.getMessage().contains("sku must be"));
        assertTrue(error.getMessage().contains("name is required"));
        assertTrue(error.getMessage().contains("unitPrice must have at most 2 decimal places"));
    }

    @Test
    void addsAndRemovesStock() {
        Product product = createWidget(10);

        service.adjustStock(product.id(), 15, "Received PO-4411");
        StockAdjustment sale = service.adjustStock(product.id(), -7, "Order #1002");

        assertEquals(18, sale.resultingQuantity());
        assertEquals(18, service.getProduct(product.id()).quantity());
        assertEquals(3, service.adjustmentHistory(product.id()).size());
    }

    @Test
    void refusesToRemoveMoreStockThanAvailable() {
        Product product = createWidget(3);

        ConflictException error = assertThrows(ConflictException.class,
                () -> service.adjustStock(product.id(), -4, "Order #1003"));

        assertTrue(error.getMessage().contains("3 on hand"));
        assertEquals(3, service.getProduct(product.id()).quantity());
    }

    @Test
    void adjustmentRequiresReasonAndNonZeroDelta() {
        Product product = createWidget(3);

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.adjustStock(product.id(), 0, " "));

        assertEquals(2, error.errors().size());
    }

    @Test
    void updatesOnlyProvidedFields() {
        Product product = createWidget(3);

        Product updated = service.updateProduct(product.id(), new ProductUpdate(null, 10, null));

        assertEquals("Widget", updated.name());
        assertEquals(10, updated.reorderLevel());
        assertEquals(new BigDecimal("4.50"), updated.unitPrice());
        assertEquals(3, updated.quantity());
    }

    @Test
    void emptyUpdateIsRejected() {
        Product product = createWidget(3);

        assertThrows(ValidationException.class,
                () -> service.updateProduct(product.id(), new ProductUpdate(null, null, null)));
    }

    @Test
    void listsProductsNeedingReorder() {
        createWidget(5);
        service.createProduct(new NewProduct("GD-200", "Gadget", 50, 10, new BigDecimal("12.00")));

        List<Product> low = service.listProductsNeedingReorder();

        assertEquals(1, low.size());
        assertEquals("WD-100", low.get(0).sku());
    }

    @Test
    void summarizesInventory() {
        createWidget(5);
        service.createProduct(new NewProduct("GD-200", "Gadget", 50, 10, new BigDecimal("12.00")));

        InventorySummary summary = service.summary();

        assertEquals(2, summary.productCount());
        assertEquals(55L, summary.totalUnits());
        assertEquals(new BigDecimal("622.50"), summary.totalStockValue());
        assertEquals(1, summary.lowStockCount());
    }

    @Test
    void deleteRemovesProductAndHistory() {
        Product product = createWidget(5);

        service.deleteProduct(product.id());

        assertThrows(NotFoundException.class, () -> service.getProduct(product.id()));
        assertThrows(NotFoundException.class, () -> service.adjustmentHistory(product.id()));
        assertThrows(NotFoundException.class, () -> service.deleteProduct(product.id()));
        assertFalse(service.listProducts().contains(product));
    }
}
