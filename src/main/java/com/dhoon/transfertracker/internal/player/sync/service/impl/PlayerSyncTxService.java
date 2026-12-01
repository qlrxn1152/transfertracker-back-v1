package com.dhoon.transfertracker.internal.player.sync.service.impl;

import com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData;
import com.dhoon.transfertracker.internal.player.sync.dto.record.PlayerSaveResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PlayerSyncTxService {

    private final PlayerRepository playerRepository;

    public PlayerSaveResponse syncPlayer(PlayerSyncData playerSyncData) {

        Player player = getOrCreatePlayer(playerSyncData);

        playerRepository.registerAliases(
                player,
                player.getPlayerName(),
                player.getPlayerNameKo(),
                playerSyncData.playerName(),
                playerSyncData.fullName(),
                EntityAliasGenerator.shortDisplayName(
                        player.getPlayerName(),
                        playerSyncData.fullName()
                )
        );

        return PlayerSaveResponse.create(player);
    }


    private Player getOrCreatePlayer(PlayerSyncData playerSyncData) {
        return playerRepository.findByApiFootballId(
                        playerSyncData.apiFootballId()
                )
                .orElseGet(() -> playerRepository.save(
                        Player.createPlayer(
                                playerSyncData.playerName(),
                                playerSyncData.apiFootballId()
                        )
                ));
    }
}