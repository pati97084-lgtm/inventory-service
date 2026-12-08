package io.github.pati97084.inventory.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RouterTest {

    private static final Router.Handler LIST = request -> Response.ok("list");
    private static final Router.Handler GET_ONE = request -> Response.ok("one");
    private static final Router.Handler DELETE_ONE = request -> Response.noContent();

    private final Router router = new Router()
            .get("/api/products", LIST)
            .get("/api/products/{id}", GET_ONE)
            .delete("/api/products/{id}", DELETE_ONE);

    @Test
    void matchesStaticRoute() {
        Router.Match match = router.match("GET", "/api/products");

        assertTrue(match instanceof Router.Found found && found.handler() == LIST);
    }

    @Test
    void capturesPathParameters() {
        Router.Match match = router.match("GET", "/api/products/42");

        Router.Found found = (Router.Found) match;
        assertTrue(found.handler() == GET_ONE);
        assertEquals(Map.of("id", "42"), found.pathParams());
    }

    @Test
    void ignoresTrailingSlash() {
        assertTrue(router.match("GET", "/api/products/") instanceof Router.Found);
    }

    @Test
    void reportsAllowedMethodsWhenPathMatchesButMethodDoesNot() {
        Router.Match match = router.match("PATCH", "/api/products/7");

        assertEquals(new Router.MethodNotAllowed(Set.of("DELETE", "GET")), match);
    }

    @Test
    void returnsNotFoundForUnknownPath() {
        assertEquals(new Router.NotFound(), router.match("GET", "/api/orders"));
        assertEquals(new Router.NotFound(), router.match("GET", "/api/products/7/extra/segments"));
    }

    @Test
    void rejectsPatternWithoutLeadingSlash() {
        assertThrows(IllegalArgumentException.class, () -> router.get("api", LIST));
    }

    @Test
    void parsesQueryStrings() {
        assertEquals(Map.of("lowStock", "true", "q", "blue widget", "flag", ""),
                ApiHandler.parseQuery("lowStock=true&q=blue+widget&flag"));
        assertTrue(ApiHandler.parseQuery(null).isEmpty());
    }

    @Test
    void jsonBodyEnforcesFieldTypes() {
        JsonBody body = JsonBody.parse("{\"name\": \"Widget\", \"qty\": 2.5, \"price\": 3, \"note\": null}");

        assertEquals("Widget", body.string("name").orElseThrow());
        assertTrue(body.string("note").isEmpty());
        int price = body.integer("price").orElseThrow();
        assertEquals(3, price);
        assertEquals(400, assertThrows(HttpException.class, () -> body.integer("qty")).status());
        assertEquals(400, assertThrows(HttpException.class, () -> body.string("price")).status());
        assertEquals(400, assertThrows(HttpException.class, () -> JsonBody.parse("[1, 2]")).status());
        assertEquals(400, assertThrows(HttpException.class, () -> JsonBody.parse("{oops")).status());
    }
}
