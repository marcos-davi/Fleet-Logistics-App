package level3.exercise3;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final Scanner scanner = new Scanner(System.in);
    private static final LogisticsManager manager = new LogisticsManager();
    private static boolean inputEnded;

    public static void main(String[] args) throws IOException {
        try (LogisticsApiServer apiServer = new LogisticsApiServer(manager, apiPort())) {
            apiServer.start();
            System.out.println("Read-only API available at http://localhost:" + apiServer.getPort() + "/api");
            runMenu();
        }
    }

    private static int apiPort() {
        String configuredPort = System.getenv("LOGISTICS_API_PORT");
        if (configuredPort == null || configuredPort.isBlank()) {
            return 8080;
        }
        try {
            return Integer.parseInt(configuredPort);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("LOGISTICS_API_PORT must be a valid port number.", exception);
        }
    }

    private static void runMenu() {
        int option;
        boolean exit = false;

        do {
            showMenu();
            option = readInt("Choose an option: ");

            switch (option) {
                case 1 -> {
                    addDriver();
                }
                case 2 -> {
                    removeDriver();

                }
                case 3 -> {
                    assignShipmentToDriver();

                }
                case 4 -> {
                    removeShipmentFromDriver();

                }
                case 5 -> {
                    showAllShipmentsByDriver();
                }
                case 6 -> {
                    calculateShipmentEstimatedDelivery();

                }
                case 7 -> {
                    calculateShipmentTotalCost();

                }
                case 0 -> {
                    exit = true;
                }
                default -> System.out.println("Invalid option. Please choose between 0 and 7.");
            }
        } while (!exit && !inputEnded);
        scanner.close();
    }


    private static void addDriver() {
        String name = readRequiredInput("Enter the driver's name: ", "Name");
        if (name == null) return;

        String licenceId = readLicenseId();
        if (licenceId == null) return;

        if (manager.addDriver(name, licenceId)) {
            System.out.println("Driver added successfully");
        } else {
            System.out.println("Error: A driver with that licenseId already exists.");
        }
    }

    private static void removeDriver() {
        String licenceId = readLicenseId();
        if (licenceId == null) return;

        if (manager.removeDriver(licenceId)) {
            System.out.println("Driver removed successfully");
        } else {
            System.out.println("Error: A driver with that licenseId doesn't exist.");
        }
    }

    private static void assignShipmentToDriver() {
        String licenceId = readLicenseId();
        if (licenceId == null) return;
        if (!manager.hasDriver(licenceId)) {
            System.out.println("Error: Driver not found.");
            return;
        }
        System.out.println("1. Standard Parcel");
        System.out.println("2. Express Envelope");
        System.out.println("3. Refrigerated Cargo");
        System.out.println("4. Heavy Pallet");
        System.out.println("5. Vehicle Transport");
        int type = readInt("Choose a shipment type: ");
        if (type < 1 || type > 5) {
            System.out.println("Error: Invalid shipment type.");
            return;
        }
        String trackingCode = readTrackingCode();
        if (trackingCode == null) {
            return;
        }
        Shipment shipment = null;


        switch (type) {
            case 1 -> {
                String zone = readRequiredInput("Enter the zone: ", "zone");
                if (zone == null) return;
                boolean isFragile = readBoolean("Is the parcel fragile?");
                if (inputEnded) return;
                shipment = new StandardParcel(trackingCode, zone, isFragile);
            }

            case 2 -> {
                String city = readRequiredInput("Enter the city: ", "city");
                if (city == null) return;
                boolean urgentMorning = readBoolean("Is urgent morning delivery required?");
                if (inputEnded) return;
                shipment = new ExpressEnvelope(trackingCode, city, urgentMorning);
            }
            case 3 -> {
                String cargoType = readRequiredInput("Enter the cargo type (General/Pharma): ", "Cargo type");
                if (cargoType == null) return;
                boolean deepFreezer = readBoolean("Does it require deep freeze?");
                if (inputEnded) return;
                shipment = new RefrigeratedCargo(trackingCode, cargoType, deepFreezer);

            }
            case 4 -> {
                String weightCategory = readRequiredInput("Enter the weight category (Standard/Overweight): ", "Weight category");
                if (weightCategory == null) return;
                shipment = new HeavyPallet(trackingCode, weightCategory);

            }
            case 5 -> {
                String vehicleType = readRequiredInput("Enter the vehicle type: ", "Vehicle type");
                if (vehicleType == null) return;
                boolean enclosedTrailer = readBoolean("Does it require an enclosed trailer?");
                if (inputEnded) return;
                shipment = new VehicleTransport(trackingCode, vehicleType, enclosedTrailer);
            }

        }
        if (manager.assignShipmentToDriver(licenceId, shipment)) {
            System.out.println("Shipment assigned successfully.");
        } else {
            System.out.println("Error: Tracking code already exists.");
        }


    }

    private static void removeShipmentFromDriver() {
        String licenceId = readLicenseId();
        if (licenceId == null) return;

        String trackingCode = readTrackingCode();
        if (trackingCode == null) return;
        if (manager.removeShipmentFromDriver(licenceId, trackingCode)) {
            System.out.println("Shipment removed successfully");
        } else {
            System.out.println("Error: Driver not found or shipment not assigned to this driver.");
        }
    }

    private static void showAllShipmentsByDriver() {
        String licenceId = readLicenseId();
        if (licenceId == null) return;

        if (!manager.hasDriver(licenceId)) {
            System.out.println("Error: Driver not found.");
            return;
        }

        List<Shipment> shipments = manager.getShipmentsByDriver(licenceId);
        if (shipments.isEmpty()) {
            System.out.println("This driver has no assigned shipments.");
            return;
        }
        for (Shipment shipment : shipments) {
            System.out.println("Tracking code: " + shipment.getTrackingCode());
            if (shipment.getDestination() != null) System.out.println("Destination: " + shipment.getDestination());
            System.out.println("Shipping cost: " + shipment.getShippingCost());
            System.out.println("Estimated days: " + shipment.getEstimatedDays());
        }
    }

    private static void calculateShipmentTotalCost() {
        String licenseId = readLicenseId();
        if (licenseId == null) return;
        String trackingCode = readTrackingCode();
        if (trackingCode == null) return;

        double cost = manager.calculateShipmentCost(licenseId, trackingCode);
        if (cost < 0) {
            System.out.println("Error: Shipment not found.");
        } else {
            System.out.println("Total shipping cost: " + cost + " €");
        }
    }

    private static void calculateShipmentEstimatedDelivery() {
        String licenseId = readLicenseId();
        if (licenseId == null) return;
        String trackingCode = readTrackingCode();
        if (trackingCode == null) return;
        int days = manager.calculateShipmentDays(licenseId, trackingCode);
        if (days < 0) {
            System.out.println("Error: Shipment not found.");
        } else {
            System.out.println("Estimated delivery time: " + days + " day(s)");

        }
    }

    private static void showMenu() {
        System.out.println("1. Add Driver");
        System.out.println("2. Remove Driver");
        System.out.println("3. Assign Shipment");
        System.out.println("4. Remove Shipment");
        System.out.println("5. Show Driver Shipments");
        System.out.println("6. Calculate Shipment Estimated Delivery (days)");
        System.out.println("7. Calculate Shipment Total Cost (€)");
        System.out.println("0. Exit");
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.println(prompt);
            if (!scanner.hasNextLine()) {
                inputEnded = true;
                System.out.println("No more input. Exiting the program...");
                return 0;
            }
            String input = scanner.nextLine().trim();
            try {
                return Integer.parseInt(input);
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter an integer number.");
            }
        }
    }

    private static String readRequiredInput(String prompt, String fieldName) {
        while (true) {
            System.out.println(prompt);
            if (!scanner.hasNextLine()) {
                inputEnded = true;
                System.out.println("No more input. Exiting the program...");
                return null;
            }
            String value = scanner.nextLine().trim();
            if (!value.isEmpty()) {
                return value;
            }
            System.out.println("Error: " + fieldName + " cannot be empty. Please try again.");
        }
    }

    private static String readLicenseId() {
        return readRequiredInput("Enter the license ID: ", "License ID");
    }

    private static String readTrackingCode() {
        return readRequiredInput("Enter the tracking code: ", "Tracking code");
    }

    private static boolean readBoolean(String prompt) {
        while (true) {
            System.out.println(prompt + " (yes/no): ");
            if (!scanner.hasNextLine()) {
                inputEnded = true;
                System.out.println("No more input. Exiting the program...");
                return false;
            }
            String input = scanner.nextLine().trim();
            if ("yes".equalsIgnoreCase(input) || "y".equalsIgnoreCase(input)) return true;
            if ("no".equalsIgnoreCase(input) || "n".equalsIgnoreCase(input)) return false;
            System.out.println("Invalid input. Please enter 'yes' or 'no'.");
        }
    }
}
