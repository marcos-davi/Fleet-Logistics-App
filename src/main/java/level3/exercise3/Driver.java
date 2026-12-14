package level3.exercise3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Driver {
    private final String name;
    private final String licenseId;
    private final List<Shipment> assignedShipments = new ArrayList<>();

    public Driver(String name, String licenseId) {
        this.name = name;
        this.licenseId = licenseId;
    }

    public String getName() {
        return name;
    }

    public String getLicenseId() {
        return licenseId;
    }

    public List<Shipment> getAssignedShipments() {
        return Collections.unmodifiableList(assignedShipments);
    }

    public void addShipment(Shipment shipment) {
        if (shipment == null || shipment.getTrackingCode() == null
                || shipment.getTrackingCode().trim().isEmpty()) {
            return;
        }
        String trackingCode = shipment.getTrackingCode().trim();
        for (Shipment assigned : assignedShipments) {
            String assignedCode = assigned.getTrackingCode();
            if (assignedCode != null && trackingCode.equalsIgnoreCase(assignedCode.trim())) {
                return;
            }
        }
        assignedShipments.add(shipment);
    }

    public boolean removeShipment(String trackingCode) {
        if (trackingCode == null || trackingCode.trim().isEmpty()) {
            return false;
        }
        String normalizedCode = trackingCode.trim();
        return assignedShipments.removeIf(shipment -> shipment.getTrackingCode() != null
                && normalizedCode.equalsIgnoreCase(shipment.getTrackingCode().trim()));
    }
}
