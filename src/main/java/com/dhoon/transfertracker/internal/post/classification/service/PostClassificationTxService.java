package com.dhoon.transfertracker.internal.post.classification.service;

import com.dhoon.transfertracker.internal.post.classification.dto.ClassifiedPost;
import com.dhoon.transfertracker.internal.post.domain.ClassificationStatus;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class PostClassificationTxService {

    private final PostRepository postRepository;
    private final PostTeamRepository postTeamRepository;
    private final PostPlayerRepository postPlayerRepository;

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;

    public void saveClassification(ClassifiedPost classifiedCorePost) {
        Long postId = classifiedCorePost.postId();

        Post post = findCorePost(postId);

        if (post.getClassificationStatus() == ClassificationStatus.COMPLETED) {
            return;
        }

        List<Team> teams = teamRepository.findAllById(classifiedCorePost.teamIds());
        List<Player> players = playerRepository.findAllById(classifiedCorePost.playerIds());

        List<PostTeam> postTeams = teams.stream()
                .map(team -> PostTeam.postAssignTeam(team, post))
                .toList();

        List<PostPlayer> postPlayers = players.stream()
                .map(player -> PostPlayer.postAssignPlayer(player, post))
                .toList();

        postTeamRepository.saveAll(postTeams);
        postPlayerRepository.saveAll(postPlayers);

        post.completeClassification();
    }

    public void failClassification(Long postId) {
        Post corePost = findCorePost(postId);

        corePost.failClassification();
    }

    public Post findCorePost(Long postId) {
        return postRepository.findById(postId)
                .orElseThrow(NotFoundPostException::new);
    }

}
