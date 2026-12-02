package com.dhoon.transfertracker.internal.transfer.sync.service.impl;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballPlayerTransfersResponse;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.transfer.sync.dto.record.*;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Transactional
@RequiredArgsConstructor
@Service
public class TransferSyncTxService {

    private final TransferRepository transferRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;


    public PlayerTransfers syncPlayerTransfers(TransferPlayerSyncData transferPlayerSyncData) {
        List<PlayerTransferSyncData> playerTransferSyncDatas = transferPlayerSyncData.transfers();

        Player player = getOrCreatePlayer(transferPlayerSyncData);
        List<PlayerTransferItem> transfers = getOrCreatePlayerTransfers(playerTransferSyncDatas, player);

        return PlayerTransfers.create(player, transfers);
    }

    private Player getOrCreatePlayer(TransferPlayerSyncData transferPlayerSyncData) {
        return playerRepository.findByApiFootballId(transferPlayerSyncData.playerId())
                .orElseGet(() -> playerRepository.save(
                        Player.createPlayer(
                                transferPlayerSyncData.playerName(),
                                transferPlayerSyncData.playerId()
                        )
                ));
    }

    private List<PlayerTransferItem> getOrCreatePlayerTransfers(List<PlayerTransferSyncData> playerTransferSyncDatas, Player player) {
        return playerTransferSyncDatas.stream()
                .map(playerTransferData -> {
                    LocalDate transferDate = playerTransferData.date();
                    String transferType = playerTransferData.type();

                    PlayerTransferTeamSyncData inTeamData = playerTransferData.inTeam();
                    PlayerTransferTeamSyncData outTeamData = playerTransferData.outTeam();

                    Team inTeam = getOrCreateTeam(inTeamData);
                    Team outTeam = getOrCreateTeam(outTeamData);
                    Transfer transfer = getOrCreateTransfer(inTeam, outTeam, player, transferDate, transferType);

                    return PlayerTransferItem.create(transfer);
                })
                .toList();
    }

    private Team getOrCreateTeam(PlayerTransferTeamSyncData teamData) {
        return teamRepository.findByApiFootballId(teamData.teamId())
                .orElseGet(() -> teamRepository.save(
                        Team.createTeam(teamData.teamName(), teamData.teamId())
                ));
    }

    private Transfer getOrCreateTransfer(Team inTeam, Team outTeam, Player player, LocalDate transferDate, String transferType) {
        return transferRepository.findTransferWithTeams(inTeam.getId(), outTeam.getId(), player.getId(), transferDate)
                .orElseGet(() -> transferRepository.save(
                        Transfer.createTransfer(player, inTeam, outTeam, transferType, transferDate)
                ));
    }












    // =================================================== //




    @Transactional(readOnly = true)
    public String getDisplayTeamName(Long teamApiId) {
        Team team = teamRepository.findByApiFootballId(teamApiId)
                .orElseThrow(NotFoundTeamException::new);

        return team.getDisplayName();
    }
}
