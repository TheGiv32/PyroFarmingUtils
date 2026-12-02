package org.potatodesigns.pyrofarmingutils.logic;

import java.util.List;

public final class WateringCanState {
    public static final int REQUIRED_CUSTOM_DURABILITY = 100;
    public static final List<String> VISUAL_STATES = List.of("empty", "partial", "full");

    private WateringCanState() {
    }

    public static boolean hasRequiredCustomDurability(int maximumDurability) {
        return maximumDurability == REQUIRED_CUSTOM_DURABILITY;
    }

    public static int normalize(int charges, int maximum) {
        return Math.max(0, Math.min(charges, maximum));
    }

    public static int afterTransfer(int charges, int maximum, int transferred) {
        int normalized = normalize(charges, maximum);
        return transferred > 0 ? Math.max(0, normalized - 1) : normalized;
    }

    public static int durabilityForCharges(int charges, int capacity, int maximumDurability) {
        if (capacity <= 0 || maximumDurability <= 0) {
            throw new IllegalArgumentException("Capacity and maximum durability must be positive.");
        }
        int normalized = normalize(charges, capacity);
        return (int) Math.round((double) normalized * maximumDurability / capacity);
    }

    public static String visualVariantForCharges(int charges, int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive.");
        }
        int normalized = normalize(charges, capacity);
        if (normalized == 0) {
            return "empty";
        }
        return normalized == capacity ? "full" : "partial";
    }
}