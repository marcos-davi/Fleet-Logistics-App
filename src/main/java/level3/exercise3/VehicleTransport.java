package level3.exercise3;

public class VehicleTransport extends Shipment{
    private final String vehicleType;
    private final boolean enclosedTrailer;
    private static final double BASE_COST = 250.0;
    private static final double LUXURY_SURCHARGE_COST = 90.0;
    private static final double ENCLOSED_TRAILER_SURCHARGE_COST = 60.0;
    private static final int BASE_DAYS = 5;
    private static final int LUXURY_ENCLOSED_TRAILER_SURCHARGE_DAYS = 1;

    public VehicleTransport(String trackingCode, String vehicleType, boolean enclosedTrailer) {
        super(trackingCode);
        this.vehicleType = vehicleType;
        this.enclosedTrailer = enclosedTrailer;
        this.setEstimatedDays(calculateEstimatedDays());
        this.setShippingCost(calculateShippingCost());
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public boolean isEnclosedTrailer() {
        return enclosedTrailer;
    }

    @Override
    public double calculateShippingCost() {
        double totalCost = BASE_COST;
        if("Luxury".equalsIgnoreCase(vehicleType)){
            totalCost += LUXURY_SURCHARGE_COST;
        }
        if(enclosedTrailer){
            totalCost += ENCLOSED_TRAILER_SURCHARGE_COST;
        }
        return totalCost;
    }

    @Override
    public int calculateEstimatedDays() {
        int totalDays = BASE_DAYS;
        if(enclosedTrailer){
            totalDays -= LUXURY_ENCLOSED_TRAILER_SURCHARGE_DAYS;
        }
        return totalDays;
    }
}
