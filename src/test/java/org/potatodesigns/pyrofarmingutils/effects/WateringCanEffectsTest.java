package org.potatodesigns.pyrofarmingutils.effects;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

class WateringCanEffectsTest {
    private final List<WateringCanEffects.Effect> playedEffects = new ArrayList<>();
    private final WateringCanEffects effects = new WateringCanEffects(
            (effect, location) -> playedEffects.add(effect));
    private final Location location = new Location(null, 0, 0, 0);

    @Test
    void collectionEffectsAreEmittedOnlyForSuccessfulCollection() {
        effects.collectionCompleted(false, location);
        assertEquals(List.of(), playedEffects);

        effects.collectionCompleted(true, location);
        assertEquals(List.of(WateringCanEffects.Effect.COLLECTION_SOUND, WateringCanEffects.Effect.SPLASH),
                playedEffects);
    }

    @Test
    void wateringEffectsAreEmittedOnlyForSuccessfulTransfer() {
        effects.stationWatered(false, location);
        assertEquals(List.of(), playedEffects);

        effects.stationWatered(true, location);
        assertEquals(List.of(WateringCanEffects.Effect.WATERING_SOUND, WateringCanEffects.Effect.SPLASH),
                playedEffects);
    }
}