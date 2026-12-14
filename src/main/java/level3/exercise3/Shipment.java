package level3.exercise3;

public abstract class Shipment {
    private final String trackingCode;
    private String destination;
    private double shippingCost;
    private int estimatedDays;

    public Shipment(String trackingCode) {
        this.trackingCode = trackingCode;
    }

    public String getTrackingCode() {
        return trackingCode;
    }

    public String getDestination() {
        return destination;
    }
    public void setDestination(String destination){
        this.destination = destination;
    }

    public double getShippingCost() {
        return shippingCost;
    }

    protected void setShippingCost(double shippingCost) {
        this.shippingCost = shippingCost;
    }

    public int getEstimatedDays() {
        return estimatedDays;
    }

    protected void setEstimatedDays(int estimatedDays) {
        this.estimatedDays = estimatedDays;
    }

    public abstract double calculateShippingCost();
    public abstract int calculateEstimatedDays();
}
