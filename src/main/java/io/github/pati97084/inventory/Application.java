package io.github.pati97084.inventory;

import com.sun.net.httpserver.HttpServer;
import io.github.pati97084.inventory.http.ApiHandler;
import io.github.pati97084.inventory.http.Response;
import io.github.pati97084.inventory.http.Router;
import io.github.pati97084.inventory.repository.InMemoryProductRepository;
import io.github.pati97084.inventory.service.InventoryService;
import io.github.pati97084.inventory.web.ProductController;
import io.github.pati97084.inventory.web.ServiceExceptionMapper;
import java.io.IOException;
import java.lang.System.Logger.Level;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Wires the service together and runs the HTTP server.
 *
 * <p>Configuration comes from environment variables:
 * <ul>
 *   <li>{@code PORT}: port to listen on (default {@code 8080}; {@code 0} picks a free port)</li>
 * </ul>
 */
public final class Application {

    private static final System.Logger LOG = System.getLogger(Application.class.getName());
    private static final int SHUTDOWN_GRACE_SECONDS = 2;

    private final HttpServer server;
    private final ExecutorService executor;

    public Application(int port) throws IOException {
        InventoryService service = new InventoryService(new InMemoryProductRepository(), Clock.systemUTC());

        Router router = new Router()
                .get("/health", request -> Response.ok(Map.of("status", "UP")));
        new ProductController(service).register(router);

        executor = Executors.newVirtualThreadPerTaskExecutor();
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new ApiHandler(router, new ServiceExceptionMapper()));
        server.setExecutor(executor);
    }

    public void start() {
        server.start();
        LOG.log(Level.INFO, "Inventory service listening on port {0,number,#}", port());
    }

    public void stop() {
        server.stop(SHUTDOWN_GRACE_SECONDS);
        executor.close();
        LOG.log(Level.INFO, "Inventory service stopped");
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public static void main(String[] args) throws IOException {
        Application app = new Application(portFromEnvironment());
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop, "shutdown"));
        app.start();
    }

    private static int portFromEnvironment() {
        String value = System.getenv().getOrDefault("PORT", "8080");
        try {
            int port = Integer.parseInt(value.strip());
            if (port < 0 || port > 65_535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("PORT must be a number between 0 and 65535, got '" + value + "'");
        }
    }
}
