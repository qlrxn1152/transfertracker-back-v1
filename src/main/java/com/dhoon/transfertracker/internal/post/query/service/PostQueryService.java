package com.dhoon.transfertracker.internal.post.query.service;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import com.dhoon.transfertracker.internal.post.query.dto.request.PostSearchCondition;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostPlayerResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostSliceResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostTeamResponse;
import com.dhoon.transfertracker.internal.post.repository.PostPlayerRepository;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import com.dhoon.transfertracker.internal.post.repository.PostTeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostQueryService {

    private final PostRepository postRepository;
    private final PostPlayerRepository postPlayerRepository;
    private final PostTeamRepository postTeamRepository;

    public PostResponse getPost(Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(NotFoundPostException::new);

        List<PostTeamResponse> teams = postTeamRepository.findAllByPostId(postId)
                .stream()
                .map(PostTeam::getTeam)
                .map(PostTeamResponse::create)
                .toList();

        List<PostPlayerResponse> players = postPlayerRepository.findAllByPostId(postId)
                .stream()
                .map(PostPlayer::getPlayer)
                .map(PostPlayerResponse::create)
                .toList();


        return PostResponse.create(post, teams, players);
    }

    public PostSliceResponse getPosts(PostSearchCondition condition, int page) {

        PageRequest pageable = PageRequest.of(page, 20);

        Slice<Post> posts = postRepository.search(condition, pageable);
        if (posts.isEmpty()) {
            return PostSliceResponse.create(
                    posts.map(post -> PostResponse.create(
                            post, List.of(), List.of()
                    ))
            );
        }


        List<Long> postIds = posts.stream()
                .map(Post::getId)
                .toList();

        List<PostTeam> postTeams = postTeamRepository.findAllByPostIds(postIds);
        List<PostPlayer> postPlayers = postPlayerRepository.findAllByPostIds(postIds);

        Map<Long, List<PostTeamResponse>> teamsByPostId = postTeams.stream()
                .collect(Collectors.groupingBy(
                        pt -> pt.getPost().getId(),
                        Collectors.mapping(
                                pt -> PostTeamResponse.create(pt.getTeam()),
                                Collectors.toList()
                        )
                ));

        Map<Long, List<PostPlayerResponse>> playersByPostId = postPlayers.stream()
                .collect(Collectors.groupingBy(
                        pp -> pp.getPost().getId(),
                        Collectors.mapping(
                                pp -> PostPlayerResponse.create(pp.getPlayer()),
                                Collectors.toList()
                        )
                ));

        Slice<PostResponse> slice = posts.map(post -> PostResponse.create(
                post,
                teamsByPostId.getOrDefault(post.getId(), List.of()),
                playersByPostId.getOrDefault(post.getId(), List.of())
        ));

        return PostSliceResponse.create(slice);
    }


}
