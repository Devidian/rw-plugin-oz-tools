package de.omegazirkel.risingworld.tools.bridge;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Optional in-process reporting contract. The provider callback must only enqueue work. */
public final class EventBridge {
    private record Provider(Consumer<AuditEvent> enqueue) { }

    private static final AtomicReference<Provider> provider = new AtomicReference<>();

    private EventBridge() { }

    /** Register one provider. Close its handle before unloading it. */
    public static AutoCloseable register(Consumer<AuditEvent> enqueue) {
        Provider registration = new Provider(Objects.requireNonNull(enqueue));
        if (!provider.compareAndSet(null, registration)) {
            throw new IllegalStateException("An event provider is already registered");
        }
        return () -> provider.compareAndSet(registration, null);
    }

    /** Builds the event only when a provider is registered and isolates construction failures. */
    public static boolean publish(Supplier<AuditEvent> eventFactory) {
        if (provider.get() == null || eventFactory == null) return false;
        try {
            return publish(eventFactory.get());
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Attempts immediate handoff. A true return value only confirms that the
     * callback returned normally. Delivery, persistence and forwarding remain optional.
     */
    public static boolean publish(AuditEvent event) {
        Provider active = provider.get();
        if (active == null || event == null) return false;
        try {
            active.enqueue().accept(event);
            return true;
        } catch (RuntimeException | LinkageError ex) {
            return false;
        }
    }
}
