package org.potatodesigns.pyrofarmingutils.effects;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;

public final class WateringCanEffects {
    private final EffectSink sink;

    public WateringCanEffects() {
        this(WateringCanEffects::play);
    }

    WateringCanEffects(EffectSink sink) {
        this.sink = Objects.requireNonNull(sink);
    }

    public void collectionCompleted(boolean successful, Location source) {
        if (!successful) {
            return;
        }
        sink.play(Effect.COLLECTION_SOUND, source);
        sink.play(Effect.SPLASH, source);
    }

    public void stationWatered(boolean successful, Location station) {
        if (!successful) {
            return;
        }
        sink.play(Effect.WATERING_SOUND, station);
        sink.play(Effect.SPLASH, station);
    }

    private static void play(Effect effect, Location location) {
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        switch (effect) {
            case COLLECTION_SOUND -> world.playSound(location, Sound.ITEM_BUCKET_FILL, 0.7f, 1.0f);
            case WATERING_SOUND -> world.playSound(location, Sound.ITEM_BUCKET_EMPTY, 0.7f, 1.0f);
            case SPLASH -> world.spawnParticle(Particle.SPLASH, location, 8, 0.25, 0.15, 0.25, 0.02);
        }
    }

    enum Effect {
        COLLECTION_SOUND,
        WATERING_SOUND,
        SPLASH
    }

    @FunctionalInterface
    interface EffectSink {
        void play(Effect effect, Location location);
    }
}