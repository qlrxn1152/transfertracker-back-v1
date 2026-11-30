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

    /**
     * Derive a short display name only when the stored initial and surname
     * corroborate tokens in the full name. Never guess a different surname.
     */
    public static String shortDisplayName(String displayName, String fullName) {
        if (displayName == null || fullName == null) return null;
        String display = displayName.strip();
        if (!display.matches("[\\p{IsLatin}]\\.?\\s+[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*")) return null;
        if (!fullName.strip().matches("[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*(?:\\s+[\\p{IsLatin}]+(?:[-'’][\\p{IsLatin}]+)*){2,}")) return null;
        String[] tokens = fullName.strip().split("\\s+");
        String[] abbreviated = display.split("\\s+");
        String initial = EntityNameNormalizer.normalize(abbreviated[0]);
        String first = EntityNameNormalizer.normalize(tokens[0]);
        if (first.length() < 2 || !first.startsWith(initial)) return null;
        String surname = EntityNameNormalizer.normalize(abbreviated[1]);
        String match = null;
        for (int i = 1; i < tokens.length; i++) {
            if (EntityNameNormalizer.normalize(tokens[i]).equals(surname)) {
                if (match != null) return null;
                match = tokens[i];
            }
        }
        return match == null ? null : tokens[0] + " " + match;
    }

    public static String text(tools.jackson.databind.JsonNode node, String field) {
        var value = node.get(field);
        return value != null && value.isString() ? value.asString() : null;
    }
}
