package com.dhoon.transfertracker.internal.mapping;

import java.util.LinkedHashMap;
import java.util.Map;

public final class EntityAliasGenerator {
    private EntityAliasGenerator() {}

    public static Map<String, String> names(String... names) {
        Map<String, String> aliases = new LinkedHashMap<>();
        for (String raw : names) {
            if (raw == null) continue;
            String name = raw.strip();
            String key = EntityNameNormalizer.normalize(name);
            if (!key.isBlank() && name.length() <= 255 && key.length() <= 255
                    && !name.equalsIgnoreCase("null")) {
                aliases.putIfAbsent(key, name);
            }
        }
        return aliases;
    }

    public static String fullName(String firstName, String lastName) {
        if (firstName == null || lastName == null || firstName.isBlank() || lastName.isBlank()
                || firstName.equalsIgnoreCase("null") || lastName.equalsIgnoreCase("null")) return null;
        return firstName.strip() + " " + lastName.strip();
    }

    public static String text(tools.jackson.databind.JsonNode node, String field) {
        var value = node.get(field);
        return value != null && value.isString() ? value.asString() : null;
    }
}
