package com.camal.crudgeneratorlatest.crudgen.core.util;

public final class Naming {
    private Naming() {}

    public static String lowerFirst(String s) {
        if (s == null || s.isBlank()) return s;
        return Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    public static String pluralize(String name) {
        String n = lowerFirst(name);
        if (n.endsWith("s") || n.endsWith("x") || n.endsWith("z") || n.endsWith("ch") || n.endsWith("sh")) {
            return n + "es";
        }
        if (n.endsWith("y") && n.length() > 1 && !isVowel(n.charAt(n.length() - 2))) {
            return n.substring(0, n.length() - 1) + "ies";
        }
        return n + "s";
    }

    private static boolean isVowel(char c) {
        return "aeiou".indexOf(Character.toLowerCase(c)) >= 0;
    }
}
