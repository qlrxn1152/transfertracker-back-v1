package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.post.sync.dto.response.GeneratedPost;
import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class PostSyncTxService {

    private final PostRepository postRepository;

    public List<Long> syncPost(List<GeneratedPost> generatedPost) {
        List<Post> posts = generatedPost.stream()
                .map(post -> Post.createPost(
                        post.journalist(),
                        post.content(),
                        post.externalPostId(),
                        post.externalPostCreatedAt(),
                        post.transferRelated()
                ))
                .toList();

        postRepository.saveAll(posts);

        return posts.stream()
                .map(Post::getId)
                .toList();
    }
}
