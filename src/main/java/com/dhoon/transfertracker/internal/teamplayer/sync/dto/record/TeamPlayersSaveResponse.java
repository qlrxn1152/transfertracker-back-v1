package com.dhoon.transfertracker.internal.teamplayer.sync.dto.record;

import java.util.List;

public record TeamPlayersSaveResponse(
        List<TeamPlayerSaveResponse> players
) {

    public static TeamPlayersSaveResponse create(List<TeamPlayerSaveResponse> players) {
        return new TeamPlayersSaveResponse(players);
    }
}
