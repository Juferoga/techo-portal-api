package co.techo.portal.access;

import java.util.Comparator;
import java.util.function.Function;

public final class Orders {

    private Orders() {
    }

    public static <T> Comparator<T> newestFirst(Function<T, String> date, Function<T, String> identifier) {
        return Comparator.comparing(date, Comparator.nullsLast(Comparator.<String>reverseOrder()))
                .thenComparing(identifier, Comparator.nullsLast(Comparator.<String>naturalOrder()));
    }
}
