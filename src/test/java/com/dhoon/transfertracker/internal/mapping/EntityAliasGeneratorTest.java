package com.dhoon.transfertracker.internal.mapping;

import com.dhoon.transfertracker.etc.mapping.EntityAliasGenerator;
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
    @Test
    void shortNamesUseCorroboratedInitialAndSurname() {
        assertThat(EntityAliasGenerator.shortDisplayName("M. Fofana", "Malick Martin Fofana")).isEqualTo("Malick Fofana");
        assertThat(EntityAliasGenerator.shortDisplayName("D. Muñoz", "Daniel Muñoz Mejía")).isEqualTo("Daniel Muñoz");
        assertThat(EntityAliasGenerator.shortDisplayName("E. Fernandez", "Enzo Jeremías Fernández")).isEqualTo("Enzo Fernández");
        assertThat(EntityAliasGenerator.shortDisplayName("I. Ndiaye", "Iliman Cheikh Baroy Ndiaye")).isEqualTo("Iliman Ndiaye");
    }

    @Test
    void shortNamesRejectUncorroboratedOrAmbiguousTokens() {
        assertThat(EntityAliasGenerator.shortDisplayName("M. Fofana", "John Martin Fofana")).isNull();
        assertThat(EntityAliasGenerator.shortDisplayName("M. Fofana", "Malick Martin Smith")).isNull();
        assertThat(EntityAliasGenerator.shortDisplayName("M. Fofana", "Malick Fofana Fofana")).isNull();
        assertThat(EntityAliasGenerator.shortDisplayName("M. Fofana", "Malick Fofana")).isNull();
        assertThat(EntityAliasGenerator.shortDisplayName("M. Fofana", null)).isNull();
    }
}
