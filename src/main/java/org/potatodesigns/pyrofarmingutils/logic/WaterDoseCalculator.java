package org.potatodesigns.pyrofarmingutils.logic;

public final class WaterDoseCalculator {
    private WaterDoseCalculator() {
    }

    public static int calculate(int configuredBaseDose, double waterUpgradeBonus,
                                boolean hasBoostPermission, boolean operator) {
        int dose = (int) (configuredBaseDose + waterUpgradeBonus);
        if (hasBoostPermission && !operator) {
            dose = (int) Math.floor(dose * 1.5);
        }
        return dose;
    }
}