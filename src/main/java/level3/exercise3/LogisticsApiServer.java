package level3.exercise3;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class LogisticsApiServer implements AutoCloseable {
    private static final int MAX_REQUEST_BYTES = 16_384;

    private final LogisticsManager manager;
    private final HttpServer server;

    public LogisticsApiServer(LogisticsManager manager, int port) throws IOException {
        this.manager = Objects.requireNonNull(manager, "manager cannot be null");
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        this.server.createContext("/api/", this::handleRequest);
    }

    public void start() {
        server.start();
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try {
            if (!addCorsHeaders(exchange)) {
                sendJson(exchange, 403, errorJson("Origin is not allowed."));
                return;
            }

            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, DELETE, OPTIONS");
                exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
                exchange.getResponseHeaders().set("Access-Control-Max-Age", "600");
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getRawPath();
            if ("/api/drivers".equals(path) && "GET".equalsIgnoreCase(method)) {
                sendJson(exchange, 200, driversJson());
                return;
            }
            if ("/api/drivers".equals(path) && "POST".equalsIgnoreCase(method)) {
                createDriver(exchange);
                return;
            }

            String[] segments = path.split("/", -1);
            if (segments.length >= 4
                    && segments[1].equals("api")
                    && segments[2].equals("drivers")
                    && !segments[3].isBlank()) {
                String licenseId = decodePathSegment(segments[3]);
                if (segments.length == 4 && "DELETE".equalsIgnoreCase(method)) {
                    removeDriver(exchange, licenseId);
                    return;
                }
                if (segments.length == 5 && "shipments".equals(segments[4])) {
                    if ("GET".equalsIgnoreCase(method)) {
                        getShipments(exchange, licenseId);
                        return;
                    }
                    if ("POST".equalsIgnoreCase(method)) {
                        createShipment(exchange, licenseId);
                        return;
                    }
                }
                if (segments.length == 6 && "shipments".equals(segments[4])
                        && !segments[5].isBlank() && "DELETE".equalsIgnoreCase(method)) {
                    removeShipment(exchange, licenseId, decodePathSegment(segments[5]));
                    return;
                }
            }

            if ("/api/drivers".equals(path)
                    || path.startsWith("/api/drivers/") && Set.of("GET", "POST", "DELETE")
                    .contains(method.toUpperCase())) {
                sendJson(exchange, 405, errorJson("Method is not allowed for this endpoint."));
            } else {
                sendJson(exchange, 404, errorJson("Endpoint not found."));
            }
        } catch (BadRequestException | JsonParseException exception) {
            sendJson(exchange, 400, errorJson(exception.getMessage()));
        } catch (LogisticsPersistenceException exception) {
            System.err.println("Logistics database operation failed: " + exception.getMessage());
            sendJson(exchange, 500, errorJson("Could not save logistics data. Check the Java server log."));
        } finally {
            exchange.close();
        }
    }

    private boolean addCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Vary", "Origin");
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        if (origin == null) {
            return true;
        }
        if (!isLocalOrigin(origin)) {
            return false;
        }
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", origin);
        return true;
    }

    private static boolean isLocalOrigin(String origin) {
        try {
            URI uri = URI.create(origin);
            String host = uri.getHost();
            return "http".equalsIgnoreCase(uri.getScheme())
                    && ("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host))
                    && uri.getUserInfo() == null
                    && (uri.getPath() == null || uri.getPath().isEmpty())
                    && uri.getQuery() == null
                    && uri.getFragment() == null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private void createDriver(HttpExchange exchange) throws IOException {
        JsonObject body = readJsonObject(exchange);
        String name = requiredString(body, "name");
        String licenseId = requiredString(body, "licenseId");
        if (!manager.addDriver(name, licenseId)) {
            sendJson(exchange, 409, errorJson("A driver with this license ID already exists."));
            return;
        }
        sendJson(exchange, 201, "{\"name\":" + jsonString(name.trim())
                + ",\"licenseId\":" + jsonString(licenseId.trim()) + "}");
    }

    private void removeDriver(HttpExchange exchange, String licenseId) throws IOException {
        if (!manager.removeDriver(licenseId)) {
            sendJson(exchange, 404, errorJson("Driver not found."));
            return;
        }
        sendNoContent(exchange);
    }

    private void getShipments(HttpExchange exchange, String licenseId) throws IOException {
        Driver driver = findDriver(licenseId);
        if (driver == null) {
            sendJson(exchange, 404, errorJson("Driver not found."));
            return;
        }
        sendJson(exchange, 200, shipmentsJson(driver));
    }

    private void createShipment(HttpExchange exchange, String licenseId) throws IOException {
        if (!manager.hasDriver(licenseId)) {
            sendJson(exchange, 404, errorJson("Driver not found."));
            return;
        }
        JsonObject body = readJsonObject(exchange);
        Shipment shipment = createShipment(body);
        String destination = optionalString(body, "destination");
        if (destination != null && !destination.isBlank()) {
            shipment.setDestination(destination.trim());
        }
        if (!manager.assignShipmentToDriver(licenseId, shipment)) {
            sendJson(exchange, 409, errorJson("A shipment with this tracking code already exists."));
            return;
        }
        sendJson(exchange, 201, "{\"trackingCode\":" + jsonString(shipment.getTrackingCode()) + "}");
    }

    private void removeShipment(HttpExchange exchange, String licenseId, String trackingCode) throws IOException {
        if (!manager.hasDriver(licenseId)) {
            sendJson(exchange, 404, errorJson("Driver not found."));
            return;
        }
        if (!manager.removeShipmentFromDriver(licenseId, trackingCode)) {
            sendJson(exchange, 404, errorJson("Shipment not found for this driver."));
            return;
        }
        sendNoContent(exchange);
    }

    private Shipment createShipment(JsonObject body) {
        String type = requiredString(body, "type");
        String trackingCode = requiredString(body, "trackingCode");
        return switch (type) {
            case "StandardParcel" -> new StandardParcel(
                    trackingCode,
                    requiredString(body, "zone"),
                    requiredBoolean(body, "fragile"));
            case "ExpressEnvelope" -> new ExpressEnvelope(
                    trackingCode,
                    requiredString(body, "city"),
                    requiredBoolean(body, "urgentMorning"));
            case "RefrigeratedCargo" -> new RefrigeratedCargo(
                    trackingCode,
                    requiredString(body, "cargoType"),
                    requiredBoolean(body, "deepFreeze"));
            case "HeavyPallet" -> new HeavyPallet(
                    trackingCode,
                    requiredString(body, "weightCategory"));
            case "VehicleTransport" -> new VehicleTransport(
                    trackingCode,
                    requiredString(body, "vehicleType"),
                    requiredBoolean(body, "enclosedTrailer"));
            default -> throw new BadRequestException("Unsupported shipment type.");
        };
    }

    private static JsonObject readJsonObject(HttpExchange exchange) throws IOException {
        byte[] requestBody = exchange.getRequestBody().readNBytes(MAX_REQUEST_BYTES + 1);
        if (requestBody.length > MAX_REQUEST_BYTES) {
            throw new BadRequestException("Request body is too large.");
        }
        JsonElement element = JsonParser.parseString(new String(requestBody, StandardCharsets.UTF_8));
        if (!element.isJsonObject()) {
            throw new BadRequestException("Request body must be a JSON object.");
        }
        return element.getAsJsonObject();
    }

    private static String requiredString(JsonObject body, String property) {
        JsonElement value = body.get(property);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank()) {
            throw new BadRequestException(property + " is required.");
        }
        return value.getAsString().trim();
    }

    private static String optionalString(JsonObject body, String property) {
        JsonElement value = body.get(property);
        if (value == null || value.isJsonNull()) {
            return null;
        }
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new BadRequestException(property + " must be a string.");
        }
        return value.getAsString();
    }

    private static boolean requiredBoolean(JsonObject body, String property) {
        JsonElement value = body.get(property);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new BadRequestException(property + " must be true or false.");
        }
        return value.getAsBoolean();
    }

    private static String decodePathSegment(String segment) {
        try {
            return URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Invalid URL path segment.");
        }
    }

    private String driversJson() {
        StringBuilder json = new StringBuilder("{\"drivers\":[");
        boolean first = true;
        for (Driver driver : manager.getDrivers()) {
            if (!first) {
                json.append(',');
            }
            json.append("{\"name\":").append(jsonString(driver.getName()))
                    .append(",\"licenseId\":").append(jsonString(driver.getLicenseId()))
                    .append('}');
            first = false;
        }
        return json.append("]}").toString();
    }

    private Driver findDriver(String licenseId) {
        for (Driver driver : manager.getDrivers()) {
            if (driver.getLicenseId().equalsIgnoreCase(licenseId.trim())) {
                return driver;
            }
        }
        return null;
    }

    private String shipmentsJson(Driver driver) {
        List<Shipment> shipments;
        synchronized (manager) {
            shipments = List.copyOf(driver.getAssignedShipments());
        }
        StringBuilder json = new StringBuilder("{\"driver\":{\"name\":")
                .append(jsonString(driver.getName()))
                .append(",\"licenseId\":").append(jsonString(driver.getLicenseId()))
                .append("},\"shipments\":[");
        boolean first = true;
        for (Shipment shipment : shipments) {
            if (!first) {
                json.append(',');
            }
            json.append("{\"trackingCode\":").append(jsonString(shipment.getTrackingCode()))
                    .append(",\"type\":").append(jsonString(shipment.getClass().getSimpleName()))
                    .append(",\"destination\":").append(jsonNullableString(shipment.getDestination()))
                    .append(",\"shippingCost\":").append(shipment.getShippingCost())
                    .append(",\"estimatedDays\":").append(shipment.getEstimatedDays());
            appendShipmentDetails(json, shipment);
            json.append('}');
            first = false;
        }
        return json.append("]}").toString();
    }

    private static void appendShipmentDetails(StringBuilder json, Shipment shipment) {
        if (shipment instanceof StandardParcel parcel) {
            json.append(",\"zone\":").append(jsonString(parcel.getZone()))
                    .append(",\"fragile\":").append(parcel.isFragile());
        } else if (shipment instanceof ExpressEnvelope envelope) {
            json.append(",\"city\":").append(jsonString(envelope.getCity()))
                    .append(",\"urgentMorning\":").append(envelope.isUrgentMorning());
        } else if (shipment instanceof RefrigeratedCargo cargo) {
            json.append(",\"cargoType\":").append(jsonString(cargo.getCargoType()))
                    .append(",\"deepFreeze\":").append(cargo.isDeepFreeze());
        } else if (shipment instanceof HeavyPallet pallet) {
            json.append(",\"weightCategory\":").append(jsonString(pallet.getWeightCategory()));
        } else if (shipment instanceof VehicleTransport transport) {
            json.append(",\"vehicleType\":").append(jsonString(transport.getVehicleType()))
                    .append(",\"enclosedTrailer\":").append(transport.isEnclosedTrailer());
        }
    }

    private static String jsonNullableString(String value) {
        return value == null ? "null" : jsonString(value);
    }

    private static String jsonString(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        return json.append('"').toString();
    }

    private static String errorJson(String message) {
        return "{\"error\":" + jsonString(message) + "}";
    }

    private static void sendNoContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
    }

    private static void sendJson(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(statusCode, response.length);
        exchange.getResponseBody().write(response);
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static final class BadRequestException extends RuntimeException {
        private BadRequestException(String message) {
            super(message);
        }
    }
}
