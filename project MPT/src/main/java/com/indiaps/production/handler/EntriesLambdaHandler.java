package com.indiaps.production.handler;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.indiaps.production.model.ProductionEntry;
import com.indiaps.production.repo.DynamoEntryRepository;
import com.indiaps.production.service.EntryService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EntriesLambdaHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private final EntryService entryService;
    private final ObjectMapper objectMapper;

    public EntriesLambdaHandler() {
        this(new EntryService(new DynamoEntryRepository()), new ObjectMapper());
    }

    public EntriesLambdaHandler(EntryService entryService, ObjectMapper objectMapper) {
        this.entryService = entryService;
        this.objectMapper = objectMapper;
    }

    private Map<String, String> corsHeaders() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        headers.put("Access-Control-Allow-Headers", "Content-Type,Authorization");
        return headers;
    }

    private APIGatewayProxyResponseEvent jsonResponse(int statusCode, Object body) {
        try {
            String json = (body instanceof String) ? (String) body : objectMapper.writeValueAsString(body);
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(statusCode)
                    .withHeaders(corsHeaders())
                    .withBody(json);
        } catch (Exception e) {
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(500)
                    .withHeaders(corsHeaders())
                    .withBody("{\"message\":\"Failed to serialize response\"}");
        }
    }

    private APIGatewayProxyResponseEvent errorResponse(int statusCode, String message) {
        return jsonResponse(statusCode, Map.of("message", message));
    }

    private String extractEntryId(APIGatewayProxyRequestEvent request) {
        if (request.getPathParameters() != null && request.getPathParameters().get("entryId") != null) {
            return request.getPathParameters().get("entryId");
        }
        String path = request.getPath();
        if (path != null && path.startsWith("/entries/")) {
            String remainder = path.substring("/entries/".length());
            int slashIdx = remainder.indexOf('/');
            return slashIdx >= 0 ? remainder.substring(0, slashIdx) : remainder;
        }
        return null;
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent request, Context context) {
        if (request == null || request.getHttpMethod() == null) {
            return errorResponse(400, "Invalid request.");
        }

        String method = request.getHttpMethod().toUpperCase();
        if ("OPTIONS".equals(method)) {
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(204)
                    .withHeaders(corsHeaders())
                    .withBody("");
        }

        String path = request.getPath() != null ? request.getPath() : "";

        try {
            if ("GET".equals(method) && path.startsWith("/entries")) {
                Map<String, String> query = request.getQueryStringParameters();
                String machineId = query != null ? query.get("machineId") : null;
                String shiftDate = query != null ? query.get("date") : null;
                List<ProductionEntry> entries = entryService.listByMachineAndDate(machineId, shiftDate);
                return jsonResponse(200, entries);
            }

            if ("POST".equals(method) && "/entries".equals(path)) {
                ProductionEntry payload = objectMapper.readValue(request.getBody(), ProductionEntry.class);
                ProductionEntry created = entryService.create(payload);
                return jsonResponse(201, created);
            }

            if ("PUT".equals(method) && path.startsWith("/entries/")) {
                String entryId = extractEntryId(request);
                ProductionEntry payload = objectMapper.readValue(request.getBody(), ProductionEntry.class);
                ProductionEntry updated = entryService.update(entryId, payload);
                return jsonResponse(200, updated);
            }

            if ("DELETE".equals(method) && path.startsWith("/entries/")) {
                String entryId = extractEntryId(request);
                boolean deleted = entryService.delete(entryId);
                if (!deleted) {
                    return errorResponse(404, "Entry not found with id: " + entryId);
                }
                return jsonResponse(200, Map.of("deleted", true, "entryId", entryId));
            }

            return errorResponse(404, "Route not found: " + method + " " + path);
        } catch (EntryService.ValidationException ex) {
            return errorResponse(400, ex.getMessage());
        } catch (EntryService.DuplicateEntryException ex) {
            return errorResponse(409, ex.getMessage());
        } catch (EntryService.NotFoundException ex) {
            return errorResponse(404, ex.getMessage());
        } catch (Exception ex) {
            return errorResponse(500, "Internal server error: " + ex.getMessage());
        }
    }
}