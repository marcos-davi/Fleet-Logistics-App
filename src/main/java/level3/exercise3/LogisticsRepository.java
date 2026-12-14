package level3.exercise3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

final class LogisticsRepository implements AutoCloseable {
    private final Path databasePath;
    private final Connection connection;

    LogisticsRepository(Path databasePath) {
        this.databasePath = Objects.requireNonNull(databasePath, "databasePath cannot be null")
                .toAbsolutePath()
                .normalize();
        Connection openedConnection = null;
        try {
            Path parent = this.databasePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            openedConnection = DriverManager.getConnection("jdbc:sqlite:" + this.databasePath);
            initializeSchema(openedConnection);
        } catch (IOException | SQLException exception) {
            if (openedConnection != null) {
                try {
                    openedConnection.close();
                } catch (SQLException closeException) {
                    exception.addSuppressed(closeException);
                }
            }
            throw new LogisticsPersistenceException(
                    "Could not open logistics database at " + this.databasePath + ".", exception);
        }
        this.connection = Objects.requireNonNull(openedConnection);
    }

    synchronized List<DriverRecord> loadDrivers() {
        String sql = "SELECT name, license_id FROM drivers ORDER BY rowid";
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {
            List<DriverRecord> drivers = new ArrayList<>();
            while (results.next()) {
                drivers.add(new DriverRecord(results.getString("name"), results.getString("license_id")));
            }
            return drivers;
        } catch (SQLException exception) {
            throw persistenceFailure("load drivers", exception);
        }
    }

    synchronized List<ShipmentRecord> loadShipments() {
        String sql = """
                SELECT tracking_code, driver_license_id, type, destination,
                       detail_text, detail_flag
                FROM shipments
                ORDER BY rowid
                """;
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery(sql)) {
            List<ShipmentRecord> shipments = new ArrayList<>();
            while (results.next()) {
                int detailFlag = results.getInt("detail_flag");
                shipments.add(new ShipmentRecord(
                        results.getString("tracking_code"),
                        results.getString("driver_license_id"),
                        results.getString("type"),
                        results.getString("destination"),
                        results.getString("detail_text"),
                        results.wasNull() ? null : detailFlag != 0));
            }
            return shipments;
        } catch (SQLException exception) {
            throw persistenceFailure("load shipments", exception);
        }
    }

    synchronized void saveDriver(Driver driver) {
        String sql = "INSERT INTO drivers (license_id, name) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, driver.getLicenseId());
            statement.setString(2, driver.getName());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw persistenceFailure("save driver", exception);
        }
    }

    synchronized void deleteDriver(String licenseId) {
        String sql = "DELETE FROM drivers WHERE license_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, licenseId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw persistenceFailure("delete driver", exception);
        }
    }

    synchronized void saveShipment(String licenseId, Shipment shipment) {
        ShipmentDetails details = ShipmentDetails.from(shipment);
        String sql = """
                INSERT INTO shipments (
                    tracking_code, driver_license_id, type, destination, detail_text, detail_flag
                ) VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, shipment.getTrackingCode().trim());
            statement.setString(2, licenseId);
            statement.setString(3, shipment.getClass().getSimpleName());
            statement.setString(4, shipment.getDestination());
            statement.setString(5, details.text());
            if (details.flag() == null) {
                statement.setNull(6, java.sql.Types.INTEGER);
            } else {
                statement.setInt(6, details.flag() ? 1 : 0);
            }
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw persistenceFailure("save shipment", exception);
        }
    }

    synchronized void deleteShipment(String licenseId, String trackingCode) {
        String sql = "DELETE FROM shipments WHERE driver_license_id = ? AND tracking_code = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, licenseId);
            statement.setString(2, trackingCode);
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw persistenceFailure("delete shipment", exception);
        }
    }

    private static void initializeSchema(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS drivers (
                        license_id TEXT PRIMARY KEY COLLATE NOCASE,
                        name TEXT NOT NULL
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS shipments (
                        tracking_code TEXT PRIMARY KEY COLLATE NOCASE,
                        driver_license_id TEXT NOT NULL COLLATE NOCASE,
                        type TEXT NOT NULL,
                        destination TEXT,
                        detail_text TEXT,
                        detail_flag INTEGER,
                        FOREIGN KEY (driver_license_id)
                            REFERENCES drivers (license_id)
                            ON DELETE CASCADE
                    )
                    """);
            statement.execute("""
                    CREATE INDEX IF NOT EXISTS shipments_driver_idx
                    ON shipments (driver_license_id)
                    """);
        }
    }

    private LogisticsPersistenceException persistenceFailure(String operation, SQLException cause) {
        return new LogisticsPersistenceException("Could not " + operation + " in " + databasePath + ".", cause);
    }

    @Override
    public synchronized void close() {
        try {
            connection.close();
        } catch (SQLException exception) {
            throw persistenceFailure("close database", exception);
        }
    }

    record DriverRecord(String name, String licenseId) {
    }

    record ShipmentRecord(
            String trackingCode,
            String licenseId,
            String type,
            String destination,
            String detailText,
            Boolean detailFlag) {
        Shipment toShipment() {
            Shipment shipment = switch (type) {
                case "StandardParcel" -> new StandardParcel(trackingCode, detailText, requiredFlag());
                case "ExpressEnvelope" -> new ExpressEnvelope(trackingCode, detailText, requiredFlag());
                case "RefrigeratedCargo" -> new RefrigeratedCargo(trackingCode, detailText, requiredFlag());
                case "HeavyPallet" -> new HeavyPallet(trackingCode, detailText);
                case "VehicleTransport" -> new VehicleTransport(trackingCode, detailText, requiredFlag());
                default -> throw new LogisticsPersistenceException(
                        "Unsupported shipment type '" + type + "' in the database.");
            };
            shipment.setDestination(destination);
            return shipment;
        }

        private boolean requiredFlag() {
            if (detailFlag == null) {
                throw new LogisticsPersistenceException(
                        "Shipment '" + trackingCode + "' has incomplete type details in the database.");
            }
            return detailFlag;
        }
    }

    private record ShipmentDetails(String text, Boolean flag) {
        static ShipmentDetails from(Shipment shipment) {
            if (shipment instanceof StandardParcel parcel) {
                return new ShipmentDetails(parcel.getZone(), parcel.isFragile());
            }
            if (shipment instanceof ExpressEnvelope envelope) {
                return new ShipmentDetails(envelope.getCity(), envelope.isUrgentMorning());
            }
            if (shipment instanceof RefrigeratedCargo cargo) {
                return new ShipmentDetails(cargo.getCargoType(), cargo.isDeepFreeze());
            }
            if (shipment instanceof HeavyPallet pallet) {
                return new ShipmentDetails(pallet.getWeightCategory(), null);
            }
            if (shipment instanceof VehicleTransport transport) {
                return new ShipmentDetails(transport.getVehicleType(), transport.isEnclosedTrailer());
            }
            throw new LogisticsPersistenceException(
                    "Unsupported shipment class '" + shipment.getClass().getName() + "'.");
        }
    }
}
