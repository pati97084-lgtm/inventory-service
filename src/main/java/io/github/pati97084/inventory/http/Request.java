package io.github.pati97084.inventory.http;

import java.util.Map;
import java.util.Optional;

/**
 * An incoming request after routing.
 *
 * @param pathParams values captured from {@code {name}} segments of the route pattern
 * @param body raw request body, empty if none was sent
 */
public record Request(
        String method,
        String path,
        Map<String, String> pathParams,
        Map<String, String> queryParams,
        String body) {

    public Request {
        pathParams = Map.copyOf(pathParams);
        queryParams = Map.copyOf(queryParams);
        body = body == null ? "" : body;
    }

    public Optional<String> queryParam(String name) {
        return Optional.ofNullable(queryParams.get(name));
    }

    public long pathParamAsLong(String name) {
        String value = pathParams.get(name);
        if (value == null) {
            throw new IllegalStateException("Route has no path parameter '" + name + "'");
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw HttpException.badRequest("Path parameter '" + name + "' must be a number");
        }
    }

    public JsonBody jsonBody() {
        return JsonBody.parse(body);
    }
}
