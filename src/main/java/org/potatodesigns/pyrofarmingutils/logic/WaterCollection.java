package org.potatodesigns.pyrofarmingutils.logic;

public final class WaterCollection {
    private WaterCollection() {
    }

    public static boolean canCollect(int charges, int capacity, boolean waterSource, boolean permitted) {
        return capacity > 0
                && waterSource
                && permitted
                && WateringCanState.normalize(charges, capacity) < capacity;
    }

    public static int chargesAfterCollection(int charges, int capacity, boolean collected) {
        int normalized = WateringCanState.normalize(charges, capacity);
        return collected ? capacity : normalized;
    }
}