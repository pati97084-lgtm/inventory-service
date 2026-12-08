package io.github.pati97084.inventory.service;

import io.github.pati97084.inventory.domain.Product;
import io.github.pati97084.inventory.domain.StockAdjustment;
import io.github.pati97084.inventory.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Business rules for products and stock levels.
 *
 * <p>Write operations are serialized so that check-then-act sequences (SKU
 * uniqueness, "enough stock to remove") stay consistent under concurrent requests.
 */
public class InventoryService {

    static final Pattern SKU_PATTERN = Pattern.compile("[A-Z0-9][A-Z0-9-]{1,31}");
    static final int MAX_NAME_LENGTH = 120;
    static final int MAX_REASON_LENGTH = 200;

    private final ProductRepository repository;
    private final Clock clock;
    private final Object writeLock = new Object();

    public InventoryService(ProductRepository repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public List<Product> listProducts() {
        return repository.findAll();
    }

    public List<Product> listProductsNeedingReorder() {
        return repository.findAll().stream().filter(Product::needsReorder).toList();
    }

    public Product getProduct(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Product " + id + " not found"));
    }

    public Product createProduct(NewProduct request) {
        List<String> errors = new ArrayList<>();
        String sku = normalizeSku(request.sku(), errors);
        String name = validateName(request.name(), errors);
        validateNotNegative("quantity", request.quantity(), errors);
        validateNotNegative("reorderLevel", request.reorderLevel(), errors);
        BigDecimal unitPrice = validatePrice(request.unitPrice(), errors);
        throwIfInvalid(errors);

        synchronized (writeLock) {
            if (repository.findBySku(sku).isPresent()) {
                throw new ConflictException("A product with SKU " + sku + " already exists");
            }
            Instant now = clock.instant();
            Product saved = repository.save(new Product(
                    0, sku, name, request.quantity(), request.reorderLevel(), unitPrice, now, now));
            if (saved.quantity() > 0) {
                repository.addAdjustment(new StockAdjustment(
                        saved.id(), saved.quantity(), "Initial stock", saved.quantity(), now));
            }
            return saved;
        }
    }

    public Product updateProduct(long id, ProductUpdate update) {
        if (update.isEmpty()) {
            throw new ValidationException("At least one of name, reorderLevel or unitPrice must be provided");
        }
        List<String> errors = new ArrayList<>();
        String name = update.name() == null ? null : validateName(update.name(), errors);
        if (update.reorderLevel() != null) {
            validateNotNegative("reorderLevel", update.reorderLevel(), errors);
        }
        BigDecimal unitPrice = update.unitPrice() == null ? null : validatePrice(update.unitPrice(), errors);
        throwIfInvalid(errors);

        synchronized (writeLock) {
            Product existing = getProduct(id);
            Product updated = existing.withDetails(
                    name != null ? name : existing.name(),
                    update.reorderLevel() != null ? update.reorderLevel() : existing.reorderLevel(),
                    unitPrice != null ? unitPrice : existing.unitPrice(),
                    clock.instant());
            return repository.save(updated);
        }
    }

    public void deleteProduct(long id) {
        synchronized (writeLock) {
            if (!repository.deleteById(id)) {
                throw new NotFoundException("Product " + id + " not found");
            }
        }
    }

    /**
     * Adds (positive {@code delta}) or removes (negative {@code delta}) stock and
     * records the change. Stock can never go below zero.
     */
    public StockAdjustment adjustStock(long id, int delta, String reason) {
        List<String> errors = new ArrayList<>();
        if (delta == 0) {
            errors.add("delta must not be zero");
        }
        if (reason == null || reason.isBlank()) {
            errors.add("reason is required");
        } else if (reason.strip().length() > MAX_REASON_LENGTH) {
            errors.add("reason must be at most " + MAX_REASON_LENGTH + " characters");
        }
        throwIfInvalid(errors);

        synchronized (writeLock) {
            Product product = getProduct(id);
            long newQuantity = (long) product.quantity() + delta;
            if (newQuantity < 0) {
                throw new ConflictException("Insufficient stock for " + product.sku() + ": "
                        + product.quantity() + " on hand, cannot remove " + Math.abs((long) delta));
            }
            if (newQuantity > Integer.MAX_VALUE) {
                throw new ValidationException("Resulting quantity is too large");
            }
            Instant now = clock.instant();
            repository.save(product.withQuantity((int) newQuantity, now));
            StockAdjustment adjustment = new StockAdjustment(id, delta, reason.strip(), (int) newQuantity, now);
            repository.addAdjustment(adjustment);
            return adjustment;
        }
    }

    public List<StockAdjustment> adjustmentHistory(long id) {
        getProduct(id);
        return repository.findAdjustments(id);
    }

    public InventorySummary summary() {
        List<Product> products = repository.findAll();
        long units = products.stream().mapToLong(Product::quantity).sum();
        BigDecimal value = products.stream()
                .map(Product::stockValue)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        int lowStock = (int) products.stream().filter(Product::needsReorder).count();
        return new InventorySummary(products.size(), units, value, lowStock);
    }

    // ------------------------------------------------------------- validation

    private static String normalizeSku(String sku, List<String> errors) {
        if (sku == null || sku.isBlank()) {
            errors.add("sku is required");
            return null;
        }
        String normalized = sku.strip().toUpperCase(Locale.ROOT);
        if (!SKU_PATTERN.matcher(normalized).matches()) {
            errors.add("sku must be 2-32 characters of letters, digits and dashes");
        }
        return normalized;
    }

    private static String validateName(String name, List<String> errors) {
        if (name == null || name.isBlank()) {
            errors.add("name is required");
            return null;
        }
        String trimmed = name.strip();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            errors.add("name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    private static void validateNotNegative(String field, int value, List<String> errors) {
        if (value < 0) {
            errors.add(field + " must not be negative");
        }
    }

    private static BigDecimal validatePrice(BigDecimal price, List<String> errors) {
        if (price == null) {
            errors.add("unitPrice is required");
            return null;
        }
        if (price.signum() < 0) {
            errors.add("unitPrice must not be negative");
        }
        if (price.stripTrailingZeros().scale() > 2) {
            errors.add("unitPrice must have at most 2 decimal places");
            return price;
        }
        return price.setScale(2);
    }

    private static void throwIfInvalid(List<String> errors) {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
