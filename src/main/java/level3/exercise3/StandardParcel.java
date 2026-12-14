package level3.exercise3;

public class StandardParcel extends Shipment{
    private final String zone;
    private final boolean isFragile;
    private static final double BASE_COST = 12.0;
    private static final double INTERNATIONAL_SURCHARGE_COST = 8.0;
    private static final double FRAGILE_SURCHARGE_COST = 5.0;
    private static final int BASE_DAYS = 3;
    private static final int INTERNATIONAL_SURCHARGE_DAYS= 4;

    public StandardParcel(String trackingCode, String zone, boolean isFragile) {
        super(trackingCode);
        this.zone = zone;
        this.isFragile = isFragile;
        setEstimatedDays(calculateEstimatedDays());
        setShippingCost(calculateShippingCost());
    }

    public String getZone() {
        return zone;
    }

    public boolean isFragile() {
        return isFragile;
    }

    @Override
    public double calculateShippingCost() {
        double totalCost = BASE_COST;
        if("International".equalsIgnoreCase(zone)){
            totalCost += INTERNATIONAL_SURCHARGE_COST;
        }
        if(isFragile){
            totalCost += FRAGILE_SURCHARGE_COST;
        }
        return totalCost;
    }

    @Override
    public int calculateEstimatedDays() {
        int totalDays = BASE_DAYS;
        if("International".equalsIgnoreCase(zone)){
            totalDays += INTERNATIONAL_SURCHARGE_DAYS;
        }
        return totalDays;
    }
}
