package com.tys.legalbases.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

/**
 * Single home of the platform's advisory-call policy: best-effort side calls
 * (chat history, metrics, document registration, context enrichment) must
 * never break the main reply. Failures are logged at WARN under the given
 * label and degrade to an empty {@link Optional} or a silent no-op.
 */
public final class Advisory {

    private static final Logger log = LoggerFactory.getLogger(Advisory.class);

    private Advisory() {
    }

    public static <T> Optional<T> get(String label, Supplier<T> supplier) {
        try {
            return Optional.ofNullable(supplier.get());
        } catch (RuntimeException e) {
            log.warn("{} failed (advisory, non-fatal): {}", label, e.getMessage());
            return Optional.empty();
        }
    }

    /** Same as {@link #get} for actions that throw checked exceptions. */
    public static <T> Optional<T> getChecked(String label, Callable<T> action) {
        try {
            return Optional.ofNullable(action.call());
        } catch (Exception e) {
            log.warn("{} failed (advisory, non-fatal): {}", label, e.getMessage());
            return Optional.empty();
        }
    }

    /** Runs the action, swallowing (and logging) any RuntimeException. */
    public static void run(String label, Runnable action) {
        get(label, () -> {
            action.run();
            return null;
        });
    }
}
