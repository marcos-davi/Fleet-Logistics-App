package level3.exercise3;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import org.junit.jupiter.api.Test;

class LogisticsManagerTest {
    @Test
    void driverApiRejectsDuplicateShipmentsAndReturnsAnUnmodifiableView() throws NoSuchMethodException {
        Method addShipment = Driver.class.getMethod("addShipment", Shipment.class);
        assertEquals(void.class, addShipment.getReturnType());

        Driver driver = new Driver("Ana", "LIC-1");
        driver.addShipment(new StandardParcel("TRK-1", "Local", false));
        driver.addShipment(new StandardParcel(" trk-1 ", "Local", true));
        List<Shipment> shipments = driver.getAssignedShipments();
        assertEquals(1, shipments.size());
        assertThrowsUnsupportedOperation(shipments);
    }

    @Test
    void managerNormalizesDriverIdsAndVehicleTransportChargesCorrectly() {
        LogisticsManager manager = new LogisticsManager();
        assertTrue(manager.addDriver("Ana", "LIC-1"));
        assertFalse(manager.addDriver("Bea", " lic-1 "));

        assertTrue(manager.assignShipmentToDriver(" lic-1 ", new VehicleTransport("TRK-1", "Luxury", false)));
        assertTrue(manager.assignShipmentToDriver("LIC-1", new VehicleTransport("TRK-2", "Luxury", true)));
        assertEquals(340.0, manager.calculateShipmentCost("LIC-1", "TRK-1"));
        assertEquals(400.0, manager.calculateShipmentCost("LIC-1", "TRK-2"));
        assertEquals(4, manager.calculateShipmentDays("LIC-1", "TRK-2"));
    }

    @Test
    void allParcelSurchargesAreApplied() {
        assertEquals(25.0, new StandardParcel("TRK-1", "International", true).calculateShippingCost());
        assertEquals(160.0, new RefrigeratedCargo("TRK-2", "Pharma", true).calculateShippingCost());
    }

    private static void assertThrowsUnsupportedOperation(List<Shipment> shipments) {
        try {
            shipments.clear();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError("Expected the shipment view to be unmodifiable");
    }
}
