package dev.activityv4.ui.animation;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class AnimationRegistry {
    public static final double IDLE_EXPIRY_SECONDS = 8.0;
    private static final double PRUNE_INTERVAL_SECONDS = 2.0;
    private static final Map<AnimationKey, AnimationSlot> SLOTS = new HashMap<AnimationKey, AnimationSlot>();
    private static double lastPrunedAt;

    private AnimationRegistry() {
    }

    public static float animate(Object owner, Object channel, double target, AnimationSpec spec) {
        return AnimationRegistry.animateFrom(owner, channel, target, target, spec);
    }

    public static float animateFrom(Object owner, Object channel, double target, double initial, AnimationSpec spec) {
        return AnimationRegistry.tweenFor(owner, channel, initial, spec).animateTo(target, spec).sampleFloat();
    }

    public static float animateToggle(Object owner, Object channel, boolean isOn, AnimationSpec enterSpec, AnimationSpec exitSpec) {
        Tween tween = AnimationRegistry.tweenFor(owner, channel, isOn ? 1.0 : 0.0, enterSpec).withFullRange(1.0);
        return tween.animateTo(isOn ? 1.0 : 0.0, isOn ? enterSpec : exitSpec).sampleFloat();
    }

    public static float animateSymmetricToggle(Object owner, Object channel, boolean isOn, AnimationSpec spec) {
        return AnimationRegistry.animateToggle(owner, channel, isOn, spec, spec);
    }

    public static float springValue(Object owner, Object channel, double target, double responseSeconds, AnimationCategory category) {
        return (float)AnimationRegistry.springFor(owner, channel, target, responseSeconds, category).follow(target);
    }

    public static Tween tweenFor(Object owner, Object channel, double initial, AnimationSpec spec) {
        AnimationSlot slot = AnimationRegistry.slotFor(owner, channel);
        if (slot.tween == null) {
            slot.tween = new Tween(spec, initial);
        }
        return slot.tween;
    }

    public static Spring springFor(Object owner, Object channel, double initial, double responseSeconds, AnimationCategory category) {
        AnimationSlot slot = AnimationRegistry.slotFor(owner, channel);
        if (slot.spring == null) {
            slot.spring = new Spring(responseSeconds, category, initial);
        }
        return slot.spring;
    }

    public static boolean hasSlot(Object owner, Object channel) {
        return SLOTS.containsKey(new AnimationKey(owner, channel));
    }

    public static void startFadingPulse(Object owner, Object channel, AnimationSpec spec) {
        AnimationSlot slot = AnimationRegistry.slotFor(owner, channel);
        slot.tween = new Tween(spec, 1.0);
        slot.tween.animateTo(0.0, spec);
    }

    public static float peekValue(Object owner, Object channel) {
        AnimationSlot slot = SLOTS.get(new AnimationKey(owner, channel));
        if (slot != null && slot.tween != null) {
            slot.lastUsedAt = AnimationClock.nowSeconds();
            return slot.tween.sampleFloat();
        }
        return 0.0f;
    }

    public static void removeOwner(Object owner) {
        SLOTS.keySet().removeIf(key -> AnimationKey.isSameOwner(key.owner, owner));
    }

    private static AnimationSlot slotFor(Object owner, Object channel) {
        AnimationSlot slot = SLOTS.computeIfAbsent(new AnimationKey(owner, channel), missingKey -> new AnimationSlot());
        slot.lastUsedAt = AnimationClock.nowSeconds();
        return slot;
    }

    public static int slotCount() {
        return SLOTS.size();
    }

    static void pruneExpired() {
        double now = AnimationClock.nowSeconds();
        if (!(now - lastPrunedAt < 2.0)) {
            lastPrunedAt = now;
            Iterator<AnimationSlot> slotIterator = SLOTS.values().iterator();
            while (slotIterator.hasNext()) {
                if (!(now - slotIterator.next().lastUsedAt > 8.0)) continue;
                slotIterator.remove();
            }
        }
    }

    static void resetRegistry() {
        SLOTS.clear();
        lastPrunedAt = 0.0;
    }

    private static final class AnimationSlot {
        Tween tween;
        Spring spring;
        double lastUsedAt;

        private AnimationSlot() {
        }
    }

    private record AnimationKey(Object owner, Object channel) {
        @Override
        public boolean equals(Object other) {
            if (!(other instanceof AnimationKey)) return false;
            AnimationKey otherKey = (AnimationKey)other;
            if (!AnimationKey.isSameOwner(this.owner, otherKey.owner)) return false;
            if (!this.channel.equals(otherKey.channel)) return false;
            return true;
        }

        @Override
        public int hashCode() {
            return 31 * (!(this.owner instanceof String) && !(this.owner instanceof Number) && !(this.owner instanceof Enum) ? System.identityHashCode(this.owner) : this.owner.hashCode()) + this.channel.hashCode();
        }

        private static boolean isSameOwner(Object first, Object second) {
            return first == second ? true : (first instanceof String || first instanceof Number || first instanceof Enum) && first.equals(second);
        }
    }
}
