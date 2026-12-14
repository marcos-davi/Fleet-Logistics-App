package level3.exercise3;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;

public class LogisticsApiMain {
    public static void main(String[] args) throws IOException, InterruptedException {
        String configuredPort = System.getenv("LOGISTICS_API_PORT");
        int port = configuredPort == null || configuredPort.isBlank()
                ? 8080
                : Integer.parseInt(configuredPort);
        String configuredDatabasePath = System.getenv("LOGISTICS_DB_PATH");
        Path databasePath = configuredDatabasePath == null || configuredDatabasePath.isBlank()
                ? Path.of("data", "fleet-logistics.db")
                : Path.of(configuredDatabasePath);

        try (LogisticsManager manager = new LogisticsManager(databasePath);
             LogisticsApiServer apiServer = new LogisticsApiServer(manager, port)) {
            apiServer.start();
            System.out.println("Logistics API running at http://localhost:" + apiServer.getPort() + "/api");
            System.out.println("SQLite database: " + databasePath.toAbsolutePath().normalize());
            new CountDownLatch(1).await();
        }
    }
}
