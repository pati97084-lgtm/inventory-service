package io.github.pati97084.inventory.http;

/**
 * An error that maps directly to an HTTP status, raised by the HTTP layer itself
 * (bad path parameters, malformed bodies, oversized requests).
 */
public class HttpException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public HttpException(int status, String message) {
        super(message);
        this.status = status;
    }

    public static HttpException badRequest(String message) {
        return new HttpException(400, message);
    }

    public int status() {
        return status;
    }
}
