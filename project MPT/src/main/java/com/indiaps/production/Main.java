package com.indiaps.production;

import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.indiaps.production.handler.EntriesLambdaHandler;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class Main {

    private static final int PORT = 8080;

    public static void main(String[] args) throws IOException {
        EntriesLambdaHandler handler = new EntriesLambdaHandler();
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        server.createContext("/", exchange -> handleExchange(exchange, handler));
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        System.out.println("Machine Production Tracker local HTTP server running on http://localhost:" + PORT);
    }

    private static void handleExchange(HttpExchange exchange, EntriesLambdaHandler handler) throws IOException {
        Headers respHeaders = exchange.getResponseHeaders();
        respHeaders.set("Access-Control-Allow-Origin", "*");
        respHeaders.set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        respHeaders.set("Access-Control-Allow-Headers", "Content-Type,Authorization");

        String method = exchange.getRequestMethod().toUpperCase();
        if ("OPTIONS".equals(method)) {
            respHeaders.set("Access-Control-Max-Age", "86400");
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        String path = exchange.getRequestURI().getPath();
        Map<String, String> queryParams = parseQuery(exchange.getRequestURI().getRawQuery());

        String body;
        try (InputStream is = exchange.getRequestBody()) {
            body = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }

        APIGatewayProxyRequestEvent lambdaReq = new APIGatewayProxyRequestEvent()
                .withHttpMethod(method)
                .withPath(path)
                .withQueryStringParameters(queryParams.isEmpty() ? null : queryParams)
                .withBody(body);

        APIGatewayProxyResponseEvent lambdaResp = handler.handleRequest(lambdaReq, null);

        int statusCode = lambdaResp.getStatusCode() != null ? lambdaResp.getStatusCode() : 200;
        if (lambdaResp.getHeaders() != null) {
            for (Map.Entry<String, String> entry : lambdaResp.getHeaders().entrySet()) {
                respHeaders.set(entry.getKey(), entry.getValue());
            }
        }

        byte[] respBytes = (lambdaResp.getBody() != null ? lambdaResp.getBody() : "")
                .getBytes(StandardCharsets.UTF_8);

        exchange.sendResponseHeaders(statusCode, respBytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(respBytes);
        }
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new HashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return map;
        }
        for (String pair : rawQuery.split("&")) {
            int eqIdx = pair.indexOf('=');
            if (eqIdx > 0) {
                String key = URLDecoder.decode(pair.substring(0, eqIdx), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(eqIdx + 1), StandardCharsets.UTF_8);
                map.put(key, val);
            }
        }
        return map;
    }
}