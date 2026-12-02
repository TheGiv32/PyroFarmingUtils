package org.potatodesigns.pyrofarmingutils.logic;

import java.util.Optional;

public record BushFruitIdentity(String harvestId, String bushId, double harvestValue) {
    public static Optional<BushFruitIdentity> fromPyroMarkers(String harvestId, String bushId,
                                                               Double harvestValue) {
        if (harvestId == null || harvestId.isBlank() || bushId == null || bushId.isBlank()
                || harvestValue == null || !Double.isFinite(harvestValue)) {
            return Optional.empty();
        }
        return Optional.of(new BushFruitIdentity(harvestId, bushId, harvestValue));
    }
}