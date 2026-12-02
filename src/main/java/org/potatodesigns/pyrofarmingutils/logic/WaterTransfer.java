package org.potatodesigns.pyrofarmingutils.logic;

public final class WaterTransfer {
    private WaterTransfer() {
    }

    public static Result calculate(int current, int maximum, int dose) {
        if (maximum <= 0 || maximum <= current || dose <= 0) {
            return new Result(current, 0);
        }
        long requested = (long) current + dose;
        int target = (int) Math.min(maximum, requested);
        return new Result(target, target - current);
    }

    public record Result(int newWater, int transferred) {
    }
}