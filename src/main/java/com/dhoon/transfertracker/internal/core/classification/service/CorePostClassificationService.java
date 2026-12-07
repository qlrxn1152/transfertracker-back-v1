package com.dhoon.transfertracker.internal.core.classification.service;

import com.dhoon.transfertracker.external.openai.dto.response.CorePostClassificationResponse;
import com.dhoon.transfertracker.external.openai.dto.response.CorePostClassificationResponse.PlayerInfo;
import com.dhoon.transfertracker.internal.core.classification.dto.ClassifiedCorePost;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.resolver.PlayerNameResolver;
import com.dhoon.transfertracker.internal.resolver.TeamNameResolver;
import com.dhoon.transfertracker.internal.team.domain.Team;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CorePostClassificationService {

    private final TeamNameResolver teamNameResolver;
    private final PlayerNameResolver playerNameResolver;
    private final PlayerRepository playerRepository;


    public ClassifiedCorePost classify(CorePostClassificationResponse response) {
        Long postId = response.postId();

        Set<Long> teamIds = response.teamNames().stream()
                .map(teamName -> resolveTeamId(postId, teamName))
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());

        Set<Long> playerIds = response.playerInfos().stream()
                .map(playerInfo -> resolvePlayerId(postId, playerInfo))
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());

        return new ClassifiedCorePost(
                postId,
                teamIds,
                playerIds
        );
    }


    private Long resolveTeamId(Long postId, String teamName) {

        List<Team> candidates =
                teamNameResolver.findCandidates(teamName);

        if (candidates.size() == 1) {
            return candidates.getFirst().getId();
        }

        log.warn(
                "팀 식별 실패. postId={}, teamName={}, candidateCount={}",
                postId, teamName, candidates.size()
        );

        return null;
    }


    private Long resolvePlayerId(Long postId, PlayerInfo playerInfo) {
        String playerName = playerInfo.playerName();

        List<Player> candidates =
                playerNameResolver.findCandidates(playerName);

        if (candidates.isEmpty()) {
            log.warn(
                    "선수 식별 실패. postId={}, playerName={}",
                    postId, playerName
            );

            return null;
        }

        if (candidates.size() == 1) {
            return candidates.getFirst().getId();
        }

        String teamName = playerInfo.teamName();

        if (teamName != null) {

            Long teamId = resolveTeamId(postId, teamName);

            if (teamId != null) {

                List<Long> candidateIds = candidates.stream()
                        .map(Player::getId)
                        .toList();

                List<Player> matchedPlayers =
                        playerRepository.findCandidatesOnTeam(
                                teamId,
                                candidateIds
                        );

                if (matchedPlayers.size() == 1) {
                    return matchedPlayers.getFirst().getId();
                }
            }
        }

        log.warn(
                "선수 후보 식별 실패. postId={}, playerName={}, teamName={}, candidateCount={}",
                postId, playerName, teamName, candidates.size()
        );

        return null;
    }
}