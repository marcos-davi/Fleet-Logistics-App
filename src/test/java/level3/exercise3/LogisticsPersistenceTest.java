package level3.exercise3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LogisticsPersistenceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void driversAndEveryShipmentTypeSurviveRestartAndDeletionsArePersisted() {
        Path databasePath = temporaryDirectory.resolve("logistics.db");
        try (LogisticsManager manager = new LogisticsManager(databasePath)) {
            assertTrue(manager.addDriver("Ana Rivera", "LIC-1"));
            assertTrue(manager.assignShipmentToDriver(
                    "LIC-1", new StandardParcel("TRK-1", "International", true)));
            assertTrue(manager.assignShipmentToDriver(
                    "LIC-1", new ExpressEnvelope("TRK-2", "Barcelona", true)));
            assertTrue(manager.assignShipmentToDriver(
                    "LIC-1", new RefrigeratedCargo("TRK-3", "Pharma", true)));
            assertTrue(manager.assignShipmentToDriver(
                    "LIC-1", new HeavyPallet("TRK-4", "Overweight")));
            assertTrue(manager.assignShipmentToDriver(
                    "LIC-1", new VehicleTransport("TRK-5", "Luxury", true)));
        }

        try (LogisticsManager manager = new LogisticsManager(databasePath)) {
            assertEquals(1, manager.getDrivers().size());
            assertEquals("Ana Rivera", manager.getDrivers().get(0).getName());

            List<Shipment> shipments = manager.getShipmentsByDriver("LIC-1");
            assertNotNull(shipments);
            assertEquals(5, shipments.size());
            assertTrue(shipments.get(0) instanceof StandardParcel);
            assertEquals("International", ((StandardParcel) shipments.get(0)).getZone());
            assertTrue(((StandardParcel) shipments.get(0)).isFragile());
            assertTrue(shipments.get(1) instanceof ExpressEnvelope);
            assertEquals("Barcelona", ((ExpressEnvelope) shipments.get(1)).getCity());
            assertTrue(((ExpressEnvelope) shipments.get(1)).isUrgentMorning());
            assertTrue(shipments.get(2) instanceof RefrigeratedCargo);
            assertEquals("Pharma", ((RefrigeratedCargo) shipments.get(2)).getCargoType());
            assertTrue(((RefrigeratedCargo) shipments.get(2)).isDeepFreeze());
            assertTrue(shipments.get(3) instanceof HeavyPallet);
            assertEquals("Overweight", ((HeavyPallet) shipments.get(3)).getWeightCategory());
            assertTrue(shipments.get(4) instanceof VehicleTransport);
            assertTrue(((VehicleTransport) shipments.get(4)).isEnclosedTrailer());
            assertEquals(25.0, manager.calculateShipmentCost("LIC-1", "TRK-1"));
            assertEquals(7, manager.calculateShipmentDays("LIC-1", "TRK-1"));

            assertTrue(manager.removeShipmentFromDriver("LIC-1", "TRK-2"));
        }

        try (LogisticsManager manager = new LogisticsManager(databasePath)) {
            assertEquals(4, manager.getShipmentsByDriver("LIC-1").size());
            assertTrue(manager.removeDriver("LIC-1"));
        }

        try (LogisticsManager manager = new LogisticsManager(databasePath)) {
            assertTrue(manager.getDrivers().isEmpty());
            assertFalse(manager.hasDriver("LIC-1"));
        }
    }
}
