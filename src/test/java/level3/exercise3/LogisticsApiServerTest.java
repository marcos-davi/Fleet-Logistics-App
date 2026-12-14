package level3.exercise3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogisticsApiServerTest {
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @TempDir
    Path temporaryDirectory;

    @Test
    void exposesDriversAndShipmentsAsJson() throws Exception {
        LogisticsManager manager = new LogisticsManager();
        assertTrue(manager.addDriver("Ana \"Núñez\"", "LIC-1"));
        assertTrue(manager.assignShipmentToDriver("LIC-1",
                new StandardParcel("TRK-1", "Local", false)));

        try (LogisticsApiServer server = new LogisticsApiServer(manager, 0)) {
            server.start();
            HttpResponse<String> drivers = get(server, "/api/drivers");
            HttpResponse<String> shipments = get(server, "/api/drivers/LIC-1/shipments");

            assertEquals(200, drivers.statusCode());
            assertTrue(drivers.body().contains("\"name\":\"Ana \\\"Núñez\\\"\""));
            assertEquals(200, shipments.statusCode());
            assertTrue(shipments.body().contains("\"trackingCode\":\"TRK-1\""));
            assertTrue(shipments.body().contains("\"type\":\"StandardParcel\""));
            assertTrue(shipments.body().contains("\"zone\":\"Local\""));
            assertTrue(shipments.body().contains("\"fragile\":false"));
            assertTrue(shipments.body().contains("\"shippingCost\":12.0"));
        }
    }

    @Test
    void reportsMissingDriverAndRejectsUnapprovedBrowserOrigins() throws Exception {
        try (LogisticsApiServer server = new LogisticsApiServer(new LogisticsManager(), 0)) {
            server.start();
            HttpResponse<String> missingDriver = get(server, "/api/drivers/UNKNOWN/shipments");
            HttpRequest forbiddenOriginRequest = HttpRequest.newBuilder(
                            URI.create(baseUrl(server) + "/api/drivers"))
                    .header("Origin", "http://evil.example")
                    .GET()
                    .build();
            HttpRequest allowedOriginRequest = HttpRequest.newBuilder(
                            URI.create(baseUrl(server) + "/api/drivers"))
                    .header("Origin", "http://127.0.0.1:5174")
                    .GET()
                    .build();
            HttpResponse<String> forbiddenOrigin = httpClient.send(
                    forbiddenOriginRequest, HttpResponse.BodyHandlers.ofString());
            HttpResponse<String> allowedOrigin = httpClient.send(
                    allowedOriginRequest, HttpResponse.BodyHandlers.ofString());

            assertEquals(404, missingDriver.statusCode());
            assertEquals(403, forbiddenOrigin.statusCode());
            assertEquals(200, allowedOrigin.statusCode());
            assertEquals("http://127.0.0.1:5174",
                    allowedOrigin.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
        }
    }

    @Test
    void supportsCreatingAndRemovingDriversAndShipments() throws Exception {
        try (LogisticsApiServer server = new LogisticsApiServer(new LogisticsManager(), 0)) {
            server.start();
            HttpResponse<String> createdDriver = request(server, "/api/drivers", "POST",
                    "{\"name\":\"Ana Rivera\",\"licenseId\":\"LIC-2\"}");
            HttpResponse<String> createdShipment = request(server, "/api/drivers/LIC-2/shipments", "POST",
                    "{\"type\":\"ExpressEnvelope\",\"trackingCode\":\"TRK-2\","
                            + "\"city\":\"Barcelona\",\"urgentMorning\":true,\"destination\":\"Barcelona\"}");
            HttpResponse<String> shipments = get(server, "/api/drivers/LIC-2/shipments");
            HttpResponse<String> removedShipment = request(
                    server, "/api/drivers/LIC-2/shipments/TRK-2", "DELETE", null);
            HttpResponse<String> removedDriver = request(server, "/api/drivers/LIC-2", "DELETE", null);

            assertEquals(201, createdDriver.statusCode());
            assertEquals(201, createdShipment.statusCode());
            assertEquals(200, shipments.statusCode());
            assertTrue(shipments.body().contains("\"city\":\"Barcelona\""));
            assertTrue(shipments.body().contains("\"urgentMorning\":true"));
            assertEquals(204, removedShipment.statusCode());
            assertEquals(204, removedDriver.statusCode());
            assertEquals("{\"drivers\":[]}", get(server, "/api/drivers").body());
        }
    }

    @Test
    void rejectsInvalidMutationPayloads() throws Exception {
        try (LogisticsApiServer server = new LogisticsApiServer(new LogisticsManager(), 0)) {
            server.start();
            HttpResponse<String> invalidDriver = request(server, "/api/drivers", "POST",
                    "{\"name\":\"\",\"licenseId\":\"LIC-3\"}");
            request(server, "/api/drivers", "POST",
                    "{\"name\":\"Ana Rivera\",\"licenseId\":\"LIC-3\"}");
            HttpResponse<String> invalidShipment = request(server, "/api/drivers/LIC-3/shipments", "POST",
                    "{\"type\":\"Unknown\",\"trackingCode\":\"TRK-3\"}");

            assertEquals(400, invalidDriver.statusCode());
            assertEquals(400, invalidShipment.statusCode());
        }
    }

    @Test
    void apiDataSurvivesRestartWhenUsingPersistentManager() throws Exception {
        Path databasePath = temporaryDirectory.resolve("api-logistics.db");
        try (LogisticsManager manager = new LogisticsManager(databasePath);
             LogisticsApiServer server = new LogisticsApiServer(manager, 0)) {
            server.start();
            assertEquals(201, request(server, "/api/drivers", "POST",
                    "{\"name\":\"Ana Rivera\",\"licenseId\":\"LIC-DB\"}").statusCode());
            assertEquals(201, request(server, "/api/drivers/LIC-DB/shipments", "POST",
                    "{\"type\":\"HeavyPallet\",\"trackingCode\":\"TRK-DB\","
                            + "\"weightCategory\":\"Overweight\",\"destination\":\"Madrid\"}").statusCode());
        }

        try (LogisticsManager manager = new LogisticsManager(databasePath);
             LogisticsApiServer server = new LogisticsApiServer(manager, 0)) {
            server.start();
            HttpResponse<String> drivers = get(server, "/api/drivers");
            HttpResponse<String> shipments = get(server, "/api/drivers/LIC-DB/shipments");

            assertTrue(drivers.body().contains("\"licenseId\":\"LIC-DB\""));
            assertTrue(shipments.body().contains("\"trackingCode\":\"TRK-DB\""));
            assertTrue(shipments.body().contains("\"weightCategory\":\"Overweight\""));
            assertTrue(shipments.body().contains("\"destination\":\"Madrid\""));
        }
    }

    private HttpResponse<String> get(LogisticsApiServer server, String path) throws Exception {
        return request(server, path, "GET", null);
    }

    private HttpResponse<String> request(
            LogisticsApiServer server, String path, String method, String body) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl(server) + path));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String baseUrl(LogisticsApiServer server) {
        return "http://127.0.0.1:" + server.getPort();
    }
}
