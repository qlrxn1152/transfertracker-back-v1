package com.dhoon.transfertracker.internal.teamplayer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTeamPlayerPlayerException extends BusinessException {

    public InvalidTeamPlayerPlayerException() {
        super(TeamPlayerErrorCode.TEAM_PLAYER_INVALID_PLAYER);
    }
}
