package org.potatodesigns.pyrofarmingutils.listener;

import java.util.Objects;
import java.util.function.Consumer;
import org.potatodesigns.pyrofarmingutils.items.BushFruitReplacementConfiguration;

public final class BushFruitReplacementRuntime {
    private final BushFruitReplacementListener listener;
    private final Consumer<BushFruitReplacementListener> registerListener;
    private boolean registered;

    public BushFruitReplacementRuntime(BushFruitReplacementListener listener,
                                       Consumer<BushFruitReplacementListener> registerListener) {
        this.listener = Objects.requireNonNull(listener);
        this.registerListener = Objects.requireNonNull(registerListener);
    }

    public void registerOnce() {
        if (registered) {
            return;
        }
        registerListener.accept(listener);
        registered = true;
    }

    public void apply(BushFruitReplacementConfiguration configuration) {
        listener.updateConfiguration(configuration);
    }

    public BushFruitReplacementConfiguration configuration() {
        return listener.configuration();
    }
}