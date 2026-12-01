package com.dhoon.transfertracker.internal.player.query.service.impl;

import com.dhoon.transfertracker.internal.player.query.dto.record.PlayerItemResponse;
import com.dhoon.transfertracker.internal.player.query.dto.record.PlayersResponse;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayerItemResponseDto;
import com.dhoon.transfertracker.internal.player.query.dto.response.PlayersResponseDto;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerIdException;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerSearchPageValueException;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Slf4j
@RequiredArgsConstructor
@Service
public class PlayerQueryOrchestrationService {

    private final PlayerQueryTxService txService;

    public PlayerItemResponse getPlayer(Long playerId) {
        validatePlayerId(playerId);

        return txService.getPlayer(playerId);
    }



    public PlayersResponse getPlayers(int page, String keyWord, LeagueCode leagueCode, Long teamId) {
        validatePageValue(page);

        PageRequest pageable = PageRequest.of(
                page,
                50,
                Sort.by(Sort.Order.asc("playerName"), Sort.Order.asc("id"))
        );

        String normalizedKeyWord = getNormalizedKeyWord(keyWord);

        return txService.getPlayers(pageable, normalizedKeyWord, leagueCode, teamId);
    }




    private String getNormalizedKeyWord(String keyWord) {
        return keyWord == null ? "" : keyWord.trim();
    }

    private void validatePlayerId(Long playerId) {
        if (playerId == null || playerId <= 0) {
            throw new InvalidPlayerIdException();
        }
    }

    private void validatePageValue(int page) {
        if (page < 0) {
            throw new InvalidPlayerSearchPageValueException();
        }
    }


}
