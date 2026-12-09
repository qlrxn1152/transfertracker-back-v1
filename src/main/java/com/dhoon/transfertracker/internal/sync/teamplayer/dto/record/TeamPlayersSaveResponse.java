package com.dhoon.transfertracker.internal.sync.teamplayer.dto.record;

import java.util.List;

public record TeamPlayersSaveResponse(
        List<TeamPlayerSaveResponse> players
) {

    public static TeamPlayersSaveResponse create(List<TeamPlayerSaveResponse> players) {
        return new TeamPlayersSaveResponse(players);
    }
}
