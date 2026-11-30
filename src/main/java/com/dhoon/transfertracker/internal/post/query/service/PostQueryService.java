package com.dhoon.transfertracker.internal.post.query.service;

import com.dhoon.transfertracker.global.exception.InvalidPageException;
import com.dhoon.transfertracker.internal.player.exception.InvalidPlayerIdException;
import com.dhoon.transfertracker.internal.player.exception.NotFoundPlayerException;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.post.dto.response.PostItemResponseDto;
import com.dhoon.transfertracker.internal.post.dto.response.PostsResponseDto;
import com.dhoon.transfertracker.internal.post.dto.response.PostTransferPreview;
import com.dhoon.transfertracker.internal.post.exception.InvalidPostIdException;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import com.dhoon.transfertracker.internal.team.exception.InvalidTeamIdException;
import com.dhoon.transfertracker.internal.team.exception.NotFoundTeamException;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.teamplayer.domain.TeamPlayer;
import com.dhoon.transfertracker.internal.teamplayer.repository.TeamPlayerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostQueryService {

    private final PostRepository postRepository;
    private final PostTeamRepository postTeamRepository;
    private final PostPlayerRepository postPlayerRepository;

    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final TeamPlayerRepository teamPlayerRepository;

    private final PostQueryTxService queryTxService;

    public PostsResponseDto getPosts(int page) {
        validatePageNotNegative(page);
        Pageable pageable = createPostPage(page);

        Page<PostItemResponseDto> postPage = withTransferPreviews(queryTxService.getPosts(pageable),
                Function.identity(), PostItemResponseDto::createPost);

        return PostsResponseDto.of(postPage);
    }

    public PostsResponseDto getTeamPosts(Long teamId, int page) {
        validateTeamId(teamId);
        validatePageNotNegative(page);

        teamRepository.findById(teamId)
                .orElseThrow(NotFoundTeamException::new);

        Pageable pageable = PageRequest.of(
                page,
                30
        );

        Page<PostItemResponseDto> postPage = withTransferPreviews(postTeamRepository.findAllByTeamId(teamId, pageable),
                PostTeam::getPost, PostItemResponseDto::createTeamPost);

        return PostsResponseDto.of(postPage);
    }

    public PostsResponseDto getJournalistPosts(PostJournalist journalist, int page) {
        if (journalist == null) {
            throw new IllegalArgumentException("Journalist 는 null 일 수 없습니다.");
        }

        validatePageNotNegative(page);
        Pageable pageable = createPostPage(page);

        Page<PostItemResponseDto> postPage = withTransferPreviews(postRepository.findAllByJournalist(journalist, pageable),
                Function.identity(), PostItemResponseDto::createPost);

        return PostsResponseDto.of(postPage);
    }





    public PostItemResponseDto getPost(Long postId) {
        validatePostId(postId);

        Post post = postRepository.findById(postId)
                .orElseThrow(NotFoundPostException::new);

        List<PostTeam> postTeams = postTeamRepository.findAllByPostId(postId);
        List<PostPlayer> postPlayers = postPlayerRepository.findAllByPostId(postId);

        return PostItemResponseDto.createPost(post)
                .withTransferPreview(PostTransferPreview.from(post, postPlayers, postTeams));
    }

    public PostsResponseDto getPlayerPosts(Long playerId, int page) {
        validatePlayerId(playerId);
        validatePageNotNegative(page);

        playerRepository.findById(playerId).orElseThrow(NotFoundPlayerException::new);

        Pageable pageable = PageRequest.of(
                page,
                10
        );

        Page<PostPlayer> postPage = postPlayerRepository.findAllByPlayerId(playerId, pageable);
        Page<PostItemResponseDto> response;

        if (teamPlayerRepository.existsByPlayerId(playerId)) {
            TeamPlayer teamPlayer = teamPlayerRepository.findByPlayerId(playerId)
                    .orElseThrow(NotFoundPlayerException::new);

            response = withTransferPreviews(postPage, PostPlayer::getPost,
                    postPlayer -> PostItemResponseDto.createTeamPlayer(postPlayer, teamPlayer));

            return PostsResponseDto.of(response);
        }

        response = withTransferPreviews(postPage, PostPlayer::getPost, PostItemResponseDto::createFaPlayer);

        return PostsResponseDto.of(response);
    }






    // ======================================================================================================== //

    // Enrich only transfer posts after pagination; two batched mapping queries
    // regardless of the number of posts. Do not infer direction from current membership.
    private <T> Page<PostItemResponseDto> withTransferPreviews(Page<T> page,
            Function<T, Post> postExtractor, Function<T, PostItemResponseDto> mapper) {
        List<Long> ids = page.getContent().stream().map(postExtractor)
                .filter(Post::isTransferRelated).map(Post::getId)
                .filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return page.map(mapper);

        Map<Long, List<PostPlayer>> players = postPlayerRepository.findAllByPostIds(ids).stream()
                .collect(Collectors.groupingBy(mapping -> mapping.getPost().getId()));
        Map<Long, List<PostTeam>> teams = postTeamRepository.findAllByPostIds(ids).stream()
                .collect(Collectors.groupingBy(mapping -> mapping.getPost().getId()));

        return page.map(item -> {
            Post post = postExtractor.apply(item);
            return mapper.apply(item).withTransferPreview(PostTransferPreview.from(post,
                    players.getOrDefault(post.getId(), List.of()),
                    teams.getOrDefault(post.getId(), List.of())));
        });
    }

    private Pageable createPostPage(int page) {
        return PageRequest.of(
                page,
                30,
                Sort.by(Sort.Order.desc("contentCreatedAt"), Sort.Order.desc("id"))
        );
    }

    private void validatePageNotNegative(int page) {
        if (page < 0) {
            throw new InvalidPageException();
        }
    }

    private static void validateTeamId(Long teamId) {
        if (teamId == null || teamId <= 0) {
            throw new InvalidTeamIdException();
        }
    }

    private static void validatePostId(Long postId) {
        if (postId == null || postId <= 0) {
            throw new InvalidPostIdException();
        }
    }

    private static void validatePlayerId(Long playerId) {
        if (playerId == null || playerId <= 0) {
            throw new InvalidPlayerIdException();
        }
    }


}
