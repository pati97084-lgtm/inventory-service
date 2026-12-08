package io.github.pati97084.inventory.web;

import io.github.pati97084.inventory.domain.Product;
import io.github.pati97084.inventory.domain.StockAdjustment;
import io.github.pati97084.inventory.http.JsonBody;
import io.github.pati97084.inventory.http.Request;
import io.github.pati97084.inventory.http.Response;
import io.github.pati97084.inventory.http.Router;
import io.github.pati97084.inventory.service.InventoryService;
import io.github.pati97084.inventory.service.NewProduct;
import io.github.pati97084.inventory.service.ProductUpdate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for products, stock adjustments and inventory totals.
 */
public final class ProductController {

    private static final String PRODUCTS = "/api/products";

    private final InventoryService service;

    public ProductController(InventoryService service) {
        this.service = service;
    }

    public void register(Router router) {
        router.get(PRODUCTS, this::list)
                .post(PRODUCTS, this::create)
                .get(PRODUCTS + "/{id}", this::get)
                .patch(PRODUCTS + "/{id}", this::update)
                .delete(PRODUCTS + "/{id}", this::delete)
                .get(PRODUCTS + "/{id}/adjustments", this::listAdjustments)
                .post(PRODUCTS + "/{id}/adjustments", this::adjustStock)
                .get("/api/inventory/summary", request -> Response.ok(service.summary()));
    }

    /** {@code GET /api/products[?lowStock=true]} */
    private Response list(Request request) {
        boolean lowStockOnly = request.queryParam("lowStock").map(Boolean::parseBoolean).orElse(false);
        List<Product> products = lowStockOnly ? service.listProductsNeedingReorder() : service.listProducts();
        return Response.ok(products.stream().map(ProductController::toJson).toList());
    }

    /** {@code POST /api/products} */
    private Response create(Request request) {
        JsonBody body = request.jsonBody();
        Product product = service.createProduct(new NewProduct(
                body.string("sku").orElse(null),
                body.string("name").orElse(null),
                body.integer("quantity").orElse(0),
                body.integer("reorderLevel").orElse(0),
                body.decimal("unitPrice").orElse(null)));
        return Response.created(toJson(product), PRODUCTS + "/" + product.id());
    }

    /** {@code GET /api/products/{id}} */
    private Response get(Request request) {
        return Response.ok(toJson(service.getProduct(request.pathParamAsLong("id"))));
    }

    /** {@code PATCH /api/products/{id}} */
    private Response update(Request request) {
        JsonBody body = request.jsonBody();
        Product product = service.updateProduct(request.pathParamAsLong("id"), new ProductUpdate(
                body.string("name").orElse(null),
                body.integer("reorderLevel").orElse(null),
                body.decimal("unitPrice").orElse(null)));
        return Response.ok(toJson(product));
    }

    /** {@code DELETE /api/products/{id}} */
    private Response delete(Request request) {
        service.deleteProduct(request.pathParamAsLong("id"));
        return Response.noContent();
    }

    /** {@code GET /api/products/{id}/adjustments} */
    private Response listAdjustments(Request request) {
        return Response.ok(service.adjustmentHistory(request.pathParamAsLong("id")));
    }

    /** {@code POST /api/products/{id}/adjustments} with {@code {"delta": -3, "reason": "Order #1001"}} */
    private Response adjustStock(Request request) {
        long id = request.pathParamAsLong("id");
        JsonBody body = request.jsonBody();
        StockAdjustment adjustment = service.adjustStock(
                id,
                body.integer("delta").orElse(0),
                body.string("reason").orElse(null));
        return Response.created(adjustment, PRODUCTS + "/" + id + "/adjustments");
    }

    static Map<String, Object> toJson(Product product) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("id", product.id());
        json.put("sku", product.sku());
        json.put("name", product.name());
        json.put("quantity", product.quantity());
        json.put("reorderLevel", product.reorderLevel());
        json.put("needsReorder", product.needsReorder());
        json.put("unitPrice", product.unitPrice());
        json.put("stockValue", product.stockValue());
        json.put("createdAt", product.createdAt());
        json.put("updatedAt", product.updatedAt());
        return json;
    }
}
