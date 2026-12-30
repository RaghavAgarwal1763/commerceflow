package com.raghav.commerceflow.apigateway;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** HTTP fixtures only; neither endpoint implements a production service. */
final class GatewayTestServer implements AutoCloseable {

    private final HttpServer server;

    GatewayTestServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api-gateway", exchange -> respond(exchange, 200, "application/json", """
                {"name":"api-gateway","profiles":["default"],"propertySources":[
                  {"name":"test-config-server","source":{"commerceflow.test.remote-config":"loaded"}}
                ]}
                """));
        server.createContext("/api/products", GatewayTestServer::productResponse);
        server.createContext("/api/inventory", exchange -> echo(exchange, "inventory-fixture", 200));
        server.createContext("/api/orders", exchange -> echo(exchange, "order-fixture", 201));
        server.createContext("/api/inventory", exchange -> {
            exchange.getResponseHeaders().add("X-Upstream", "inventory-fixture");
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            respond(exchange, 200, "text/plain", exchange.getRequestMethod() + "|" + exchange.getRequestURI() + "|" + body);
        });
        server.start();
    }

    String uri() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static void productResponse(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().add("X-Upstream", "product-fixture");
        if (exchange.getRequestURI().getPath().endsWith("/missing")) {
            respond(exchange, 404, "text/plain", "Product not found");
            return;
        }
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String echo = exchange.getRequestMethod() + "|" + exchange.getRequestURI() + "|"
                + exchange.getRequestHeaders().getFirst("X-Test-Header") + "|" + body;
        respond(exchange, exchange.getRequestMethod().equals("POST") ? 201 : 200, "text/plain", echo);
    }

    private static void echo(HttpExchange exchange, String upstream, int status) throws IOException {
        exchange.getResponseHeaders().add("X-Upstream", upstream);
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        respond(exchange, status, "text/plain", exchange.getRequestMethod() + "|" + exchange.getRequestURI() + "|" + body);
    }

    private static void respond(HttpExchange exchange, int status, String contentType, String body)
            throws IOException {
        try (exchange) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
