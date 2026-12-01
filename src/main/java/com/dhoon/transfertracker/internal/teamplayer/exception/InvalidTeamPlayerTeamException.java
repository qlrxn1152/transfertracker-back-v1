package com.dhoon.transfertracker.internal.teamplayer.exception;

import com.dhoon.transfertracker.global.exception.BusinessException;

public class InvalidTeamPlayerTeamException extends BusinessException {

    public InvalidTeamPlayerTeamException() {
        super(TeamPlayerErrorCode.TEAM_PLAYER_INVALID_TEAM);
    }
}
