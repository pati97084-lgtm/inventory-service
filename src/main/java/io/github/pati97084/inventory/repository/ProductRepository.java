package io.github.pati97084.inventory.repository;

import io.github.pati97084.inventory.domain.Product;
import io.github.pati97084.inventory.domain.StockAdjustment;
import java.util.List;
import java.util.Optional;

/**
 * Storage for products and their stock adjustment history.
 */
public interface ProductRepository {

    /** All products, ordered by id. */
    List<Product> findAll();

    Optional<Product> findById(long id);

    Optional<Product> findBySku(String sku);

    /**
     * Inserts the product if its id is {@code 0} (assigning a new id), otherwise replaces
     * the stored product with the same id.
     *
     * @return the stored product
     */
    Product save(Product product);

    /** Removes the product and its adjustment history. Returns {@code false} if it did not exist. */
    boolean deleteById(long id);

    void addAdjustment(StockAdjustment adjustment);

    /** Adjustments for one product, oldest first. */
    List<StockAdjustment> findAdjustments(long productId);
}
