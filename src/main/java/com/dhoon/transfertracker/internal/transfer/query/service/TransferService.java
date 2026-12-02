package com.dhoon.transfertracker.internal.transfer.query.service;

import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.AllTransfersDetails;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.PlayerTransfers;
import com.dhoon.transfertracker.internal.transfer.query.dto.record.TransferDetail;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.AllTransfersResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.PlayerTransfersResponseDto;
import com.dhoon.transfertracker.internal.transfer.query.dto.response.TransferDetailResponseDto;
import org.springframework.data.domain.Pageable;

public interface TransferService {

    PlayerTransfers getPlayerTransfers(Long playerId);

    TransferDetail getTransfer(Long transferId);

    AllTransfersDetails getTransfers(Pageable pageable, String keyWord, LeagueCode leagueCode, Long teamId);

    AllTransfersDetails getTeamTransfers(Long teamId, Pageable pageable, String keyWord);




}
