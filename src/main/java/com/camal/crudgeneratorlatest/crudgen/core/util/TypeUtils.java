package com.camal.crudgeneratorlatest.crudgen.core.util;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.temporal.TemporalAccessor;
import java.util.UUID;

public final class TypeUtils {
    private TypeUtils() {}

    public static boolean isSimpleScalar(Class<?> t) {
        if (t == null) return false;
        if (t.isPrimitive()) return true;

        if (t.isEnum()) return true;

        if (t == String.class) return true;
        if (t == UUID.class) return true;

        if (Number.class.isAssignableFrom(t)) return true;
        if (t == BigDecimal.class || t == BigInteger.class) return true;

        if (t == Boolean.class || t == Character.class) return true;

        // java.time.* (LocalDate, Instant, etc.)
        if (TemporalAccessor.class.isAssignableFrom(t)) return true;

        return false;
    }
}
