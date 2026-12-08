package io.github.pati97084.inventory.http;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import io.github.pati97084.inventory.json.Json;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.System.Logger.Level;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Bridges the JDK HTTP server to the {@link Router}: reads the request, dispatches
 * it, turns exceptions into JSON error responses and writes the result.
 *
 * <p>{@link HttpException}s are answered with their own status. Other
 * exceptions are offered to the application's {@link ExceptionMapper}; anything
 * it does not handle becomes a 500 and is logged.
 */
public final class ApiHandler implements HttpHandler {

    /** Translates application exceptions into responses. */
    @FunctionalInterface
    public interface ExceptionMapper {
        Optional<Response> map(Exception exception);
    }

    static final int MAX_BODY_BYTES = 1024 * 1024;

    private static final System.Logger LOG = System.getLogger(ApiHandler.class.getName());

    private final Router router;
    private final ExceptionMapper exceptionMapper;

    public ApiHandler(Router router, ExceptionMapper exceptionMapper) {
        this.router = router;
        this.exceptionMapper = exceptionMapper;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        long started = System.nanoTime();
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        Response response;
        try {
            response = dispatch(exchange, method, path);
        } catch (Exception e) {
            response = toErrorResponse(e, method, path);
        }

        try {
            write(exchange, response);
        } finally {
            exchange.close();
            long millis = (System.nanoTime() - started) / 1_000_000;
            LOG.log(Level.INFO, "{0} {1} -> {2} ({3} ms)", method, path, response.status(), millis);
        }
    }

    private Response dispatch(HttpExchange exchange, String method, String path) throws Exception {
        return switch (router.match(method, path)) {
            case Router.Found found -> {
                Request request = new Request(method, path, found.pathParams(),
                        parseQuery(exchange.getRequestURI().getRawQuery()), readBody(exchange));
                yield found.handler().handle(request);
            }
            case Router.MethodNotAllowed notAllowed ->
                    Response.error(405, "Method " + method + " not allowed for " + path)
                            .withHeader("Allow", String.join(", ", notAllowed.allowedMethods()));
            case Router.NotFound notFound -> Response.error(404, "No resource at " + path);
        };
    }

    private Response toErrorResponse(Exception e, String method, String path) {
        if (e instanceof HttpException http) {
            return Response.error(http.status(), http.getMessage());
        }
        Optional<Response> mapped = exceptionMapper.map(e);
        if (mapped.isPresent()) {
            return mapped.get();
        }
        LOG.log(Level.ERROR, "Unhandled error for " + method + " " + path, e);
        return Response.error(500, "Internal server error");
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            byte[] bytes = in.readNBytes(MAX_BODY_BYTES + 1);
            if (bytes.length > MAX_BODY_BYTES) {
                throw new HttpException(413, "Request body exceeds " + MAX_BODY_BYTES + " bytes");
            }
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int equals = pair.indexOf('=');
            String name = equals < 0 ? pair : pair.substring(0, equals);
            String value = equals < 0 ? "" : pair.substring(equals + 1);
            params.putIfAbsent(decode(name), decode(value));
        }
        return params;
    }

    private static String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw HttpException.badRequest("Malformed query string");
        }
    }

    private static void write(HttpExchange exchange, Response response) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        response.headers().forEach(headers::set);

        if (response.body() == null) {
            exchange.sendResponseHeaders(response.status(), -1);
            return;
        }
        byte[] bytes = Json.stringify(response.body()).getBytes(StandardCharsets.UTF_8);
        headers.set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(response.status(), bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
