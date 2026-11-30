package com.dhoon.transfertracker.internal.mapping;

import java.text.Normalizer;
import java.util.Locale;

public final class EntityNameNormalizer {
    private EntityNameNormalizer() {}
    public static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
