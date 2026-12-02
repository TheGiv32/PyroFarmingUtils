package org.potatodesigns.pyrofarmingutils.logic;

import java.util.Map;
import java.util.Optional;

public final class BushFruitInventoryDiff {
    private BushFruitInventoryDiff() {
    }

    public static Optional<BushFruitIdentity> findSingleAddedFruit(Map<BushFruitIdentity, Integer> before,
                                                                   Map<BushFruitIdentity, Integer> after) {
        BushFruitIdentity addedFruit = null;
        for (Map.Entry<BushFruitIdentity, Integer> entry : after.entrySet()) {
            int amountAdded = entry.getValue() - before.getOrDefault(entry.getKey(), 0);
            if (amountAdded <= 0) {
                continue;
            }
            if (amountAdded != 1 || addedFruit != null) {
                return Optional.empty();
            }
            addedFruit = entry.getKey();
        }
        return Optional.ofNullable(addedFruit);
    }
}