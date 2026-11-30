package com.dhoon.transfertracker.internal.mapping;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class EntityAliasGeneratorTest {
    @Test
    void normalizedAliasesAreDeduplicated() {
        var aliases = EntityAliasGenerator.names("Paris Saint-Germain", "Paris Saint Germain", "파리 생제르맹", "파리생제르맹", null);
        assertThat(aliases).hasSize(2);
        assertThat(aliases.get("parissaintgermain")).isEqualTo("Paris Saint-Germain");
    }

    @Test
    void accentAndPunctuationVariantsShareTheSameKey() {
        assertThat(EntityAliasGenerator.names("D. Muñoz", "D Munoz")).hasSize(1);
    }

    @Test
    void fullNameRequiresBothSourceFields() {
        assertThat(EntityAliasGenerator.fullName("Jack", "Grealish")).isEqualTo("Jack Grealish");
        assertThat(EntityAliasGenerator.fullName(null, "Grealish")).isNull();
        assertThat(EntityAliasGenerator.fullName("null", "Grealish")).isNull();
        assertThat(EntityAliasGenerator.names("", "null", null)).isEmpty();
    }
}
