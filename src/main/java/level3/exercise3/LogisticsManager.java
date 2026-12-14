package level3.exercise3;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LogisticsManager implements AutoCloseable {
    private static final double COST_NOT_FOUND = -1.0;
    private static final int DAYS_NOT_FOUND = -1;
    private final List<Driver> drivers = new ArrayList<>();
    private final LogisticsRepository repository;

    public LogisticsManager() {
        this.repository = null;
    }

    public LogisticsManager(Path databasePath) {
        this.repository = new LogisticsRepository(databasePath);
        restoreData();
    }

    public synchronized boolean addDriver(String name, String licenseId) {
        if (isBlank(name) || isBlank(licenseId)) {
            return false;
        }
        String normalizedLicenseId = licenseId.trim();
        if (findDriverById(normalizedLicenseId) != null) {
            return false;
        }
        Driver driver = new Driver(name.trim(), normalizedLicenseId);
        if (repository != null) {
            repository.saveDriver(driver);
        }
        drivers.add(driver);
        return true;
    }

    public synchronized boolean removeDriver(String licenseId) {
        Driver driver = findDriverById(licenseId);
        if (driver == null) {
            return false;
        }
        if (repository != null) {
            repository.deleteDriver(driver.getLicenseId());
        }
        return drivers.remove(driver);
    }

    public synchronized boolean assignShipmentToDriver(String licenseId, Shipment shipment) {
        // 1. Validar que el envío y su código no sean nulos ni vacíos
        if (shipment == null || isBlank(shipment.getTrackingCode())) {
            return false;
        }

        // 2. Buscar al conductor; si no existe, abortar
        Driver driver = findDriverById(licenseId);
        if (driver == null) {
            return false;
        }

        // 3. Comprobar que el trackingCode no exista ya en NINGÚN conductor de la flota
        if (trackingCodeExists(shipment.getTrackingCode())) {
            return false;
        }

        if (repository != null) {
            repository.saveShipment(driver.getLicenseId(), shipment);
        }
        driver.addShipment(shipment);
        return true;
    }

    public synchronized boolean removeShipmentFromDriver(String licenseId, String trackingCode) {
        Driver driver = findDriverById(licenseId);
        Shipment shipment = findShipmentByCode(driver, trackingCode);
        if (shipment == null) {
            return false;
        }
        if (repository != null) {
            repository.deleteShipment(driver.getLicenseId(), shipment.getTrackingCode());
        }
        return driver.removeShipment(shipment.getTrackingCode());
    }

    public synchronized List<Shipment> getShipmentsByDriver(String licenseId) {
        Driver driver = findDriverById(licenseId);
        return driver == null ? null : List.copyOf(driver.getAssignedShipments());
    }

    public synchronized double calculateShipmentCost(String licenseId, String trackingCode) {
        Driver driver = findDriverById(licenseId);
        if (driver == null || isBlank(trackingCode)) {
            return COST_NOT_FOUND;
        }
        Shipment shipment = findShipmentByCode(driver, trackingCode);
        return shipment == null ? COST_NOT_FOUND : shipment.getShippingCost();
    }

    public synchronized int calculateShipmentDays(String licenseId, String trackingCode) {
        Driver driver = findDriverById(licenseId);
        if (driver == null || isBlank(trackingCode)) {
            return DAYS_NOT_FOUND;
        }
        Shipment shipment = findShipmentByCode(driver, trackingCode);
        return shipment == null ? DAYS_NOT_FOUND : shipment.getEstimatedDays();
    }

    public synchronized boolean hasDriver(String licenseId) {
        return findDriverById(licenseId) != null;
    }

    public synchronized List<Driver> getDrivers() {
        return Collections.unmodifiableList(new ArrayList<>(drivers));
    }

    private void restoreData() {
        try {
            for (LogisticsRepository.DriverRecord record : repository.loadDrivers()) {
                drivers.add(new Driver(record.name(), record.licenseId()));
            }
            for (LogisticsRepository.ShipmentRecord record : repository.loadShipments()) {
                Driver driver = findDriverById(record.licenseId());
                Shipment shipment = record.toShipment();
                if (driver == null || trackingCodeExists(record.trackingCode())) {
                    throw new LogisticsPersistenceException(
                            "Stored shipment '" + record.trackingCode()
                                    + "' could not be restored for driver '" + record.licenseId() + "'.");
                }
                driver.addShipment(shipment);
            }
        } catch (RuntimeException exception) {
            try {
                repository.close();
            } catch (RuntimeException closeException) {
                exception.addSuppressed(closeException);
            }
            throw exception;
        }
    }

    private Driver findDriverById(String licenseId) {
        if (isBlank(licenseId)) {
            return null;
        }
        String id = licenseId.trim();
        for (Driver driver : drivers) {
            if (driver.getLicenseId().equalsIgnoreCase(id)) {
                return driver;
            }
        }
        return null;
    }

    private Shipment findShipmentByCode(Driver driver, String trackingCode) {
        if (driver == null || isBlank(trackingCode)) {
            return null;
        }
        String code = trackingCode.trim();
        for (Shipment shipment : driver.getAssignedShipments()) {
            String storedCode = shipment.getTrackingCode();
            if (storedCode != null && code.equalsIgnoreCase(storedCode.trim())) {
                return shipment;
            }
        }
        return null;
    }

    private boolean trackingCodeExists(String trackingCode) {
        for (Driver driver : drivers) {
            if (findShipmentByCode(driver, trackingCode) != null) {
                return true;
            }
        }
        return false;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Override
    public void close() {
        if (repository != null) {
            repository.close();
        }
    }

}
