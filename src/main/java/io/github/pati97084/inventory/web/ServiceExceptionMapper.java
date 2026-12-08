package io.github.pati97084.inventory.web;

import io.github.pati97084.inventory.http.ApiHandler;
import io.github.pati97084.inventory.http.Response;
import io.github.pati97084.inventory.service.ConflictException;
import io.github.pati97084.inventory.service.NotFoundException;
import io.github.pati97084.inventory.service.ValidationException;
import java.util.Optional;

/**
 * Maps service-layer exceptions to HTTP error responses.
 */
public final class ServiceExceptionMapper implements ApiHandler.ExceptionMapper {

    @Override
    public Optional<Response> map(Exception exception) {
        return switch (exception) {
            case NotFoundException e -> Optional.of(Response.error(404, e.getMessage()));
            case ConflictException e -> Optional.of(Response.error(409, e.getMessage()));
            case ValidationException e -> Optional.of(Response.error(400, "Validation failed", e.errors()));
            default -> Optional.empty();
        };
    }
}
