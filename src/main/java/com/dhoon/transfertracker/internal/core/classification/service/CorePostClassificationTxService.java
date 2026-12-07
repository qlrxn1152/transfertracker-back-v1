package com.dhoon.transfertracker.internal.core.classification.service;

import com.dhoon.transfertracker.internal.core.classification.dto.ClassifiedCorePost;
import com.dhoon.transfertracker.internal.core.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.domain.CorePostPlayer;
import com.dhoon.transfertracker.internal.core.domain.CorePostTeam;
import com.dhoon.transfertracker.internal.core.exception.NotFoundCorePostException;
import com.dhoon.transfertracker.internal.core.repository.CorePostPlayerRepository;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.core.repository.CorePostTeamRepository;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class CorePostClassificationTxService {

    private final CorePostRepository corePostRepository;
    private final CorePostTeamRepository corePostTeamRepository;
    private final CorePostPlayerRepository corePostPlayerRepository;

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;

    public void saveClassification(ClassifiedCorePost classifiedCorePost) {
        Long postId = classifiedCorePost.postId();

        CorePost corePost = findCorePost(postId);

        if (corePost.getClassificationStatus() == ClassificationStatus.COMPLETED) {
            return;
        }

        List<Team> teams = teamRepository.findAllById(classifiedCorePost.teamIds());
        List<Player> players = playerRepository.findAllById(classifiedCorePost.playerIds());

        List<CorePostTeam> corePostTeams = teams.stream()
                .map(team -> CorePostTeam.create(corePost, team))
                .toList();

        List<CorePostPlayer> corePostPlayers = players.stream()
                .map(player -> CorePostPlayer.create(corePost, player))
                .toList();

        corePostTeamRepository.saveAll(corePostTeams);
        corePostPlayerRepository.saveAll(corePostPlayers);

        corePost.completeClassification();
    }

    public void failClassification(Long postId) {
        CorePost corePost = findCorePost(postId);

        corePost.failClassification();
    }

    public CorePost findCorePost(Long postId) {
        return corePostRepository.findById(postId)
                .orElseThrow(NotFoundCorePostException::new);
    }

}
