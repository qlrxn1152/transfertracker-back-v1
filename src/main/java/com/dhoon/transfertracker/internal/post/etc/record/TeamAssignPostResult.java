package com.dhoon.transfertracker.internal.post.etc.record;

import java.util.List;

public record TeamAssignPostResult (
        Long postId,
        List<String> teamNames,
        List<String> playerNames,
        TransferContext transferContext
){
    // Preserve compatibility with existing callers and old classifier responses.
    public TeamAssignPostResult(Long postId, List<String> teamNames, List<String> playerNames) {
        this(postId, teamNames, playerNames, null);
    }

    public record TransferContext(String playerName, String fromTeamName, String toTeamName, String stage) {}
}
