package dev.activityv4.util;

import dev.activityv4.module.setting.NumberSetting;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public final class Reaction {
    private final NumberSetting min;
    private final NumberSetting max;
    private Object subject;
    private long readyAt;

    public Reaction(NumberSetting min, NumberSetting max) {
        this.min = min;
        this.max = max;
    }

    public Reaction sibling() {
        return new Reaction(this.min, this.max);
    }

    public boolean ready(Object subject) {
        if (subject == null) {
            this.reset();
            return false;
        }
        long now = System.nanoTime();
        if (!subject.equals(this.subject)) {
            this.subject = subject;
            this.readyAt = now + this.roll();
        }
        return now >= this.readyAt;
    }

    public boolean ready(boolean wanted) {
        return this.ready(wanted ? Boolean.TRUE : null);
    }

    public void reset() {
        this.subject = null;
    }

    private long roll() {
        double high;
        double low = Math.min(this.min.get(), this.max.get());
        double seconds = low == (high = Math.max(this.min.get(), this.max.get())) ? low : ThreadLocalRandom.current().nextDouble(low, high);
        return (long)(seconds * 1.0E9);
    }
}
