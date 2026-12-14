package level3.exercise3;

public class RefrigeratedCargo extends Shipment {
    private final String cargoType;
    private final boolean deepFreeze;
    private static final double BASE_COST = 95.0;
    private static final double PHARMA_SURCHARGE = 40.0;
    private static final double DEEP_FREEZE_SURCHARGE_COST = 25.0;
    private static final int BASE_DAYS = 2;
    private static final int DEEP_FREEZE_SURCHARGE = 1;

    public RefrigeratedCargo(String trackingCode, String cargoType, boolean deepFreeze) {
        super(trackingCode);
        this.cargoType = cargoType;
        this.deepFreeze = deepFreeze;
        this.setEstimatedDays(calculateEstimatedDays());
        this.setShippingCost(calculateShippingCost());

    }

    public String getCargoType() {
        return cargoType;
    }

    public boolean isDeepFreeze() {
        return deepFreeze;
    }

    @Override
    public double calculateShippingCost() {
        double totalCost = BASE_COST;
        if ("Pharma".equalsIgnoreCase(cargoType)) {
            totalCost += PHARMA_SURCHARGE;
        }
        if (deepFreeze) {
            totalCost += DEEP_FREEZE_SURCHARGE_COST;
        }
        return totalCost;
    }

    @Override
    public int calculateEstimatedDays() {
        int totalDays = BASE_DAYS;
        if (isDeepFreeze()){
            totalDays += DEEP_FREEZE_SURCHARGE;

        }
        return totalDays;
    }
}
