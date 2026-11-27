package com.tys.legalbases.knowledge;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

public final class Strings {

    private Strings() {}

    /** First candidate that is neither null nor blank; callers choose their own fallback via Optional. */
    public static Optional<String> firstNonBlank(String... candidates) {
        return Stream.of(candidates)
                .filter(Objects::nonNull)
                .filter(Predicate.not(String::isBlank))
                .findFirst();
    }
}
