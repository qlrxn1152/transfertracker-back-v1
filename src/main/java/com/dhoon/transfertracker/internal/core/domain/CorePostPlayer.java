package com.dhoon.transfertracker.internal.core.domain;

import com.dhoon.transfertracker.internal.player.domain.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "core_post_player",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_core_post_player", columnNames = {"core_post_id", "player_id"})
        },
        indexes = {
                @Index(name = "idx_core_post_player_player_id", columnList = "player_id")
        }
)
public class CorePostPlayer {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "core_post_player_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "core_post_id", nullable = false)
    private CorePost corePost;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;


    public static CorePostPlayer create(CorePost corePost, Player player) {
        return new CorePostPlayer(corePost, player);
    }


    private CorePostPlayer(CorePost corePost, Player player) {

        if (corePost == null) {
            throw new IllegalArgumentException("올바르지 않은 corePost 값입니다.");
        }

        if (player == null) {
            throw new IllegalArgumentException("올바르지 않은 player 값입니다.");
        }


        this.corePost = corePost;
        this.player = player;
    }


}
