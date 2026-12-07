package com.dhoon.transfertracker.internal.post.etc.record;
import java.util.List;
public record PostNewsAnalysis(Long postId, String newsType, List<Context> transferContexts) {
    public record Context(String playerName, String playerNameKo, String fromTeamName,
                          String toTeamName, String stage, String evidence) {}
}
