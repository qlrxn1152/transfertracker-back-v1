package com.dhoon.transfertracker.internal.post.dto.response;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import java.util.List;
import java.util.Objects;

public record PostTransferPreview(
        String stage, PlayerSummary player, TeamSummary fromTeam, TeamSummary toTeam,
        List<PlayerSummary> relatedPlayers, List<TeamSummary> relatedTeams
) {
    public record PlayerSummary(Long playerId, String playerName, String photoUrl) {
        static PlayerSummary from(Player p) {
            return new PlayerSummary(p.getId(), p.getDisplayName(),
                    "https://media.api-sports.io/football/players/" + p.getApiFootballId() + ".png");
        }
    }

    public record TeamSummary(Long teamId, String teamName, String logoUrl) {
        static TeamSummary from(Team t) {
            return new TeamSummary(t.getId(), t.getDisplayName(),
                    "https://media.api-sports.io/football/teams/" + t.getApiFootballId() + ".png");
        }
    }

    public static PostTransferPreview from(Post post, List<PostPlayer> playerMappings, List<PostTeam> teamMappings) {
        if (!post.isTransferRelated()) return null;
        List<PlayerSummary> players = playerMappings.stream().map(PostPlayer::getPlayer)
                .map(PlayerSummary::from).distinct().toList();
        List<TeamSummary> teams = teamMappings.stream().map(PostTeam::getTeam)
                .map(TeamSummary::from).distinct().toList();


        PlayerSummary explicit = post.getTransferPlayerId() == null ? null : players.stream()
                .filter(p -> Objects.equals(p.playerId(), post.getTransferPlayerId())).findFirst().orElse(null);
        PlayerSummary subject = explicit;
        if (subject == null && post.getTransferPlayerName() != null)
            subject = new PlayerSummary(null, post.getTransferPlayerName(), null);
        TeamSummary origin = findTeam(teams, post.getTransferFromTeamId());
        TeamSummary destination = findTeam(teams, post.getTransferToTeamId());
        if (origin == null && post.getTransferFromTeamName() != null)
            origin = new TeamSummary(null, post.getTransferFromTeamName(), null);
        if (destination == null && post.getTransferToTeamName() != null)
            destination = new TeamSummary(null, post.getTransferToTeamName(), null);
        if (subject == null && origin == null && destination == null && post.getTransferStage() == null
                && players.isEmpty() && teams.isEmpty()) return null;
        if (origin != null && destination != null && ((origin.teamId() != null && Objects.equals(origin.teamId(), destination.teamId()))
                || origin.teamName().equalsIgnoreCase(destination.teamName()))) {
            origin = null;
            destination = null;
        }
        return new PostTransferPreview(post.getTransferStage(), subject,
                origin, destination, players, teams);
    }

    public static PostTransferPreview fromContext(com.dhoon.transfertracker.internal.post.domain.PostTransferContext c,
            java.util.Map<Long, Player> players, java.util.Map<Long, Team> teams) {
        Player p = c.getPlayerId() == null ? null : players.get(c.getPlayerId());
        Team f = c.getFromTeamId() == null ? null : teams.get(c.getFromTeamId());
        Team t = c.getToTeamId() == null ? null : teams.get(c.getToTeamId());
        var subject = p == null ? new PlayerSummary(null,
                c.getPlayerNameKo() == null ? c.getPlayerName() : c.getPlayerNameKo(), null) : PlayerSummary.from(p);
        var origin = f == null ? (c.getFromTeamName() == null ? null : new TeamSummary(null, c.getFromTeamName(), null)) : TeamSummary.from(f);
        var destination = t == null ? (c.getToTeamName() == null ? null : new TeamSummary(null, c.getToTeamName(), null)) : TeamSummary.from(t);
        return new PostTransferPreview(c.getStage(), subject, origin, destination, List.of(), List.of());
    }

    public static List<PostTransferPreview> preserveLegacy(List<PostTransferPreview> current, PostTransferPreview legacy) {
        if (current == null || current.isEmpty() || legacy == null || legacy.player() == null
                || legacy.player().playerId() == null) return current;
        // Only fill display metadata for an already identified role. Never infer a
        // missing destination from the old single-story representation.
        return current.stream().map(item -> {
            if (item.player() == null || !Objects.equals(item.player().playerId(), legacy.player().playerId())) return item;
            return new PostTransferPreview(item.stage(), item.player(),
                    enrichTeam(item.fromTeam(), legacy.fromTeam()), enrichTeam(item.toTeam(), legacy.toTeam()),
                    item.relatedPlayers(), item.relatedTeams());
        }).toList();
    }

    private static TeamSummary enrichTeam(TeamSummary current, TeamSummary legacy) {
        if (current == null || legacy == null || legacy.teamId() == null || current.teamId() != null) return current;
        var a = com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(current.teamName());
        var b = com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(legacy.teamName());
        return !a.isBlank() && a.equals(b) ? legacy : current;
    }

    private static TeamSummary findTeam(List<TeamSummary> teams, Long id) {
        if (id == null) return null;
        return teams.stream().filter(t -> Objects.equals(t.teamId(), id)).findFirst().orElse(null);
    }
}
