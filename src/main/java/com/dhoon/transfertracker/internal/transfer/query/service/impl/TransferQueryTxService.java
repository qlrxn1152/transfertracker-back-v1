package com.dhoon.transfertracker.internal.transfer.query.service.impl;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import com.dhoon.transfertracker.internal.transfer.exception.NotFoundTransferException;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.AllTransfersDetails;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransferItem;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.AllTransfersResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.PlayerTransferItemResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.PlayerTransfersResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.TransferDetailResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.TransferResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.repository.TransferQueryRepository;
import com.dhoon.transfertracker.internal.transfer.repository.TransferRepository;
import com.dhoon.transfertracker.internal.transfer.query.service.TransferService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
@Service
public class TransferQueryTxService implements TransferService {

    private final TransferRepository transferRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;

    private final TransferQueryRepository transferQueryRepository;


    @Override
    public PlayerTransfers getPlayerTransfers(Long playerId) {
        Player player = playerRepository.findById(playerId)
                .orElseThrow(NotFoundPlayerException::new);

        List<PlayerTransferItem> playerTransfers = transferRepository.findPlayerTransfersWithDetail(playerId)
                .stream()
                .map(PlayerTransferItem::create)
                .toList();

        return PlayerTransfers.create(player, playerTransfers);
    }

    @Override
    public TransferDetail getTransfer(Long transferId) {
        Transfer transfer = transferRepository.findByIdWithDetail(transferId)
                .orElseThrow(NotFoundTransferException::new);

        return TransferDetail.create(transfer);
    }

    @Override
    public AllTransfersDetails getTransfers(Pageable pageable, String keyWord, LeagueCode leagueCode, Long teamId) {
        Slice<TransferDetail> slice = transferQueryRepository.findTransfers(pageable, keyWord, leagueCode, teamId)
                .map(TransferDetail::create);


        return AllTransfersDetails.create(slice);
    }


    // 팀 상세에서 보여주는 이적정보
    @Override
    public AllTransfersDetails getTeamTransfers(Long teamId, Pageable pageable, String keyWord) {
        if (!teamRepository.existsById(teamId)) {
            throw new NotFoundTeamException();
        }

        return getTransfers(pageable, keyWord, null, teamId);
    }




















}
