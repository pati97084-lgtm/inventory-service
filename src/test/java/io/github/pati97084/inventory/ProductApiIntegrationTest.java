package io.github.pati97084.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.pati97084.inventory.json.Json;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Starts the real server on a random port and exercises the API over HTTP.
 */
class ProductApiIntegrationTest {

    private Application app;
    private HttpClient client;
    private String baseUrl;

    @BeforeEach
    void startServer() throws IOException {
        app = new Application(0);
        app.start();
        baseUrl = "http://127.0.0.1:" + app.port();
        client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
    }

    @AfterEach
    void stopServer() {
        app.stop();
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/json");
        request.method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        return client.send(request.build(), BodyHandlers.ofString());
    }

    private static Map<?, ?> object(HttpResponse<String> response) {
        return (Map<?, ?>) Json.parse(response.body());
    }

    private long createProduct(String sku, int quantity, int reorderLevel) throws Exception {
        HttpResponse<String> response = send("POST", "/api/products", """
                {"sku": "%s", "name": "Product %s", "quantity": %d, "reorderLevel": %d, "unitPrice": 9.99}
                """.formatted(sku, sku, quantity, reorderLevel));
        assertEquals(201, response.statusCode());
        return ((BigDecimal) object(response).get("id")).longValueExact();
    }

    @Test
    void healthCheck() throws Exception {
        HttpResponse<String> response = send("GET", "/health", null);

        assertEquals(200, response.statusCode());
        assertEquals("{\"status\":\"UP\"}", response.body());
    }

    @Test
    void createAndFetchProduct() throws Exception {
        HttpResponse<String> created = send("POST", "/api/products",
                "{\"sku\": \"kb-001\", \"name\": \"Mechanical Keyboard\", \"quantity\": 12, \"reorderLevel\": 4, \"unitPrice\": 89.5}");

        assertEquals(201, created.statusCode());
        assertEquals("/api/products/1", created.headers().firstValue("Location").orElseThrow());
        assertTrue(created.headers().firstValue("Content-Type").orElseThrow().startsWith("application/json"));

        Map<?, ?> product = object(send("GET", "/api/products/1", null));
        assertEquals("KB-001", product.get("sku"));
        assertEquals(new BigDecimal("89.50"), product.get("unitPrice"));
        assertEquals(new BigDecimal("1074.00"), product.get("stockValue"));
        assertEquals(Boolean.FALSE, product.get("needsReorder"));
    }

    @Test
    void stockAdjustmentsUpdateQuantityAndHistory() throws Exception {
        long id = createProduct("MS-010", 10, 3);

        HttpResponse<String> sale = send("POST", "/api/products/" + id + "/adjustments",
                "{\"delta\": -8, \"reason\": \"Order #1001\"}");
        assertEquals(201, sale.statusCode());
        assertEquals(new BigDecimal("2"), object(sale).get("resultingQuantity"));

        List<?> history = (List<?>) Json.parse(send("GET", "/api/products/" + id + "/adjustments", null).body());
        assertEquals(2, history.size());

        List<?> lowStock = (List<?>) Json.parse(send("GET", "/api/products?lowStock=true", null).body());
        assertEquals(1, lowStock.size());
    }

    @Test
    void overdrawingStockIsAConflict() throws Exception {
        long id = createProduct("MS-011", 1, 0);

        HttpResponse<String> response = send("POST", "/api/products/" + id + "/adjustments",
                "{\"delta\": -2, \"reason\": \"Order #1002\"}");

        assertEquals(409, response.statusCode());
        assertTrue(object(response).get("error").toString().contains("Insufficient stock"));
    }

    @Test
    void validationErrorsListEveryProblem() throws Exception {
        HttpResponse<String> response = send("POST", "/api/products",
                "{\"sku\": \"\", \"quantity\": -1, \"unitPrice\": -5}");

        assertEquals(400, response.statusCode());
        Map<?, ?> error = object(response);
        assertEquals("Validation failed", error.get("error"));
        assertEquals(4, ((List<?>) error.get("details")).size());
    }

    @Test
    void duplicateSkuIsAConflict() throws Exception {
        createProduct("DUP-1", 1, 0);

        HttpResponse<String> response = send("POST", "/api/products",
                "{\"sku\": \"dup-1\", \"name\": \"Again\", \"unitPrice\": 1}");

        assertEquals(409, response.statusCode());
    }

    @Test
    void patchUpdatesDetails() throws Exception {
        long id = createProduct("PT-1", 5, 1);

        HttpResponse<String> response = send("PATCH", "/api/products/" + id, "{\"unitPrice\": 12.25}");

        assertEquals(200, response.statusCode());
        assertEquals(new BigDecimal("12.25"), object(response).get("unitPrice"));
        assertEquals("Product PT-1", object(response).get("name"));
    }

    @Test
    void deleteThenGetReturnsNotFound() throws Exception {
        long id = createProduct("DEL-1", 0, 0);

        assertEquals(204, send("DELETE", "/api/products/" + id, null).statusCode());
        assertEquals(404, send("GET", "/api/products/" + id, null).statusCode());
    }

    @Test
    void summaryTotalsInventory() throws Exception {
        createProduct("SUM-1", 10, 2);
        createProduct("SUM-2", 1, 2);

        Map<?, ?> summary = object(send("GET", "/api/inventory/summary", null));

        assertEquals(new BigDecimal("2"), summary.get("productCount"));
        assertEquals(new BigDecimal("11"), summary.get("totalUnits"));
        assertEquals(new BigDecimal("109.89"), summary.get("totalStockValue"));
        assertEquals(new BigDecimal("1"), summary.get("lowStockCount"));
    }

    @Test
    void protocolErrors() throws Exception {
        assertEquals(400, send("POST", "/api/products", "{not json").statusCode());
        assertEquals(400, send("GET", "/api/products/abc", null).statusCode());
        assertEquals(404, send("GET", "/api/orders", null).statusCode());

        HttpResponse<String> notAllowed = send("PUT", "/api/products/1", "{}");
        assertEquals(405, notAllowed.statusCode());
        assertEquals("DELETE, GET, PATCH", notAllowed.headers().firstValue("Allow").orElseThrow());
    }
}
