package dev.activityv4.event;

import dev.activityv4.feature.FeatureModule;
import dev.activityv4.util.ActivityLog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class EventBus {
    private static final Comparator<Subscription> SUBSCRIPTION_ORDER = Comparator.comparingInt((Subscription subscription) -> -subscription.weight).thenComparingLong(subscription -> subscription.sequence);
    private static final Subscription[] NO_SUBSCRIPTIONS = new Subscription[0];
    private static final Map<Class<?>, Subscription[]> SUBSCRIPTIONS = new ConcurrentHashMap();
    private static final Object REGISTRY_LOCK = new Object();
    private static long nextSequence;

    private EventBus() {
    }

    public static <E> void subscribe(Object owner, Class<E> eventType, Consumer<? super E> listener) {
        EventBus.subscribeWithPriority(owner, eventType, EventPriority.NORMAL, listener);
    }

    public static <E> void subscribeWithPriority(Object owner, Class<E> eventType, EventPriority priority, Consumer<? super E> listener) {
        Object lock = REGISTRY_LOCK;
        synchronized (lock) {
            Subscription[] existing = SUBSCRIPTIONS.getOrDefault(eventType, NO_SUBSCRIPTIONS);
            Subscription[] updated = Arrays.copyOf(existing, existing.length + 1);
            updated[existing.length] = new Subscription(owner, event -> listener.accept((E)event), priority.weight, nextSequence++);
            Arrays.sort(updated, SUBSCRIPTION_ORDER);
            SUBSCRIPTIONS.put(eventType, updated);
        }
    }

    public static void unsubscribeAll(Object owner) {
        Object lock = REGISTRY_LOCK;
        synchronized (lock) {
            for (Map.Entry<Class<?>, Subscription[]> subscriptionEntry : SUBSCRIPTIONS.entrySet()) {
                Subscription[] current = subscriptionEntry.getValue();
                ArrayList<Subscription> remaining = new ArrayList<Subscription>(current.length);
                for (Subscription subscription : current) {
                    if (subscription.owner == owner) continue;
                    remaining.add(subscription);
                }
                if (remaining.size() == current.length) continue;
                subscriptionEntry.setValue(remaining.toArray(NO_SUBSCRIPTIONS));
            }
        }
    }

    public static <E> E post(E event) {
        CancellableEvent cancellableCast;
        Subscription[] listeners = SUBSCRIPTIONS.get(event.getClass());
        if (listeners == null) {
            return event;
        }
        CancellableEvent cancellable = event instanceof CancellableEvent ? (cancellableCast = (CancellableEvent)event) : null;
        for (Subscription subscription : listeners) {
            if (cancellable != null && cancellable.isCancelled()) break;
            try {
                subscription.handler.accept(event);
            }
            catch (Throwable error) {
                Object failedOwner = subscription.owner;
                if (failedOwner instanceof FeatureModule) {
                    FeatureModule failedModule = (FeatureModule)failedOwner;
                    failedModule.disableAfterError(error);
                    continue;
                }
                ActivityLog.LOGGER.error("A Specter+ listener for {} failed", (Object)event.getClass().getSimpleName(), (Object)error);
            }
        }
        return event;
    }

    public static boolean hasListeners(Class<?> eventType) {
        Subscription[] subscriptions = SUBSCRIPTIONS.get(eventType);
        return subscriptions != null && subscriptions.length > 0;
    }

    private record Subscription(Object owner, Consumer<Object> handler, int weight, long sequence) {
    }
}
