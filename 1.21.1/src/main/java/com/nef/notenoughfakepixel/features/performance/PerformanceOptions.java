package com.nef.notenoughfakepixel.features.performance;

import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.SimpleOption;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

public final class PerformanceOptions {
    private record Override(Object preference, Object forced, Runnable restore) {}

    private static final Map<SimpleOption<?>, Override> OVERRIDES = new IdentityHashMap<>();
    private static boolean saving;

    private PerformanceOptions() {}

    static void apply(GameOptions options, boolean reduceBlocks, boolean fastGraphics, boolean disableShadows) {
        if (options == null) return;
        set(options.getGraphicsMode(), reduceBlocks || fastGraphics ? GraphicsMode.FAST : null);
        set(options.getAo(), reduceBlocks ? Boolean.FALSE : null);
        set(options.getEntityShadows(), disableShadows ? Boolean.FALSE : null);
        setParticles(options.getParticles(), fastGraphics);
    }

    private static <T extends Enum<T>> void setParticles(SimpleOption<T> mode, boolean enabled) {
        // ParticlesMode moved packages between the two supported versions.
        T minimal = enabled ? Enum.valueOf(mode.getValue().getDeclaringClass(), "MINIMAL") : null;
        set(mode, minimal);
    }

    private static <T> void set(SimpleOption<T> option, T forced) {
        T current = option.getValue();
        if (forced == null) {
            Override saved = OVERRIDES.remove(option);
            if (saved != null && Objects.equals(current, saved.forced())) saved.restore().run();
        } else if (!Objects.equals(current, forced)) {
            OVERRIDES.put(option, new Override(current, forced, () -> option.setValue(current)));
            option.setValue(forced);
        }
    }

    public static void write(Runnable original) {
        boolean previous = saving;
        saving = true;
        try {
            original.run();
        } finally {
            saving = previous;
        }
    }

    public static Object savedValue(SimpleOption<?> option, Object value) {
        if (!saving) return value;
        Override saved = OVERRIDES.get(option);
        return saved != null && Objects.equals(value, saved.forced()) ? saved.preference() : value;
    }
}
