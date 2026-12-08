package io.github.pati97084.inventory.repository;

import io.github.pati97084.inventory.domain.Product;
import io.github.pati97084.inventory.domain.StockAdjustment;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe in-memory repository. Data is lost when the process stops.
 */
public final class InMemoryProductRepository implements ProductRepository {

    private final Map<Long, Product> products = new ConcurrentHashMap<>();
    private final Map<Long, List<StockAdjustment>> adjustments = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    @Override
    public List<Product> findAll() {
        return products.values().stream().sorted(Comparator.comparingLong(Product::id)).toList();
    }

    @Override
    public Optional<Product> findById(long id) {
        return Optional.ofNullable(products.get(id));
    }

    @Override
    public Optional<Product> findBySku(String sku) {
        return products.values().stream().filter(p -> p.sku().equalsIgnoreCase(sku)).findFirst();
    }

    @Override
    public Product save(Product product) {
        Product stored = product.id() == 0 ? product.withId(nextId.getAndIncrement()) : product;
        products.put(stored.id(), stored);
        return stored;
    }

    @Override
    public boolean deleteById(long id) {
        adjustments.remove(id);
        return products.remove(id) != null;
    }

    @Override
    public void addAdjustment(StockAdjustment adjustment) {
        adjustments.computeIfAbsent(adjustment.productId(), id -> new CopyOnWriteArrayList<>()).add(adjustment);
    }

    @Override
    public List<StockAdjustment> findAdjustments(long productId) {
        return List.copyOf(adjustments.getOrDefault(productId, List.of()));
    }
}
