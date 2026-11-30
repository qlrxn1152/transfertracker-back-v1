package com.dhoon.transfertracker.internal.player.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "player_alias")
public class PlayerAlias {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "alias_id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;
    @Column(name = "alias_name", nullable = false)
    private String aliasName;
    @Column(name = "normalized_name", nullable = false)
    private String normalizedName;

    public static PlayerAlias of(Player entity, String name) {
        String key = EntityNameNormalizer.normalize(name);
        if (key.isBlank() || name.length() > 255 || key.length() > 255) throw new IllegalArgumentException("Invalid alias");
        PlayerAlias alias = new PlayerAlias();
        alias.player = java.util.Objects.requireNonNull(entity);
        alias.aliasName = name.strip();
        alias.normalizedName = key;
        return alias;
    }
}
