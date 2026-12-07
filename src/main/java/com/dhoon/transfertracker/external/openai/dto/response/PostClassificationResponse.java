package com.dhoon.transfertracker.external.openai.dto.response;

import java.util.List;

public record PostClassificationResponse(
        Long postId,
        List<String> teamNames,
        List<PlayerInfo> playerInfos
) {

    public record PlayerInfo(String playerName, String teamName) {

    }
}


