package com.dhoon.transfertracker.internal.core.sync.service;

import com.dhoon.transfertracker.external.x.client.XClient;
import com.dhoon.transfertracker.external.x.dto.response.XPostsResponse;
import com.dhoon.transfertracker.internal.core.exception.InvalidJournalistException;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.core.sync.dto.response.CollectedPost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@Slf4j
@RequiredArgsConstructor
public class CorePostCollectionService {

    private final XClient xClient;
    private final CorePostRepository corePostRepository;

    public List<CollectedPost> collectPosts(PostJournalist journalist) {
        if (journalist == null) {
            throw new InvalidJournalistException();
        }

        List<XPostsResponse.Post> posts = xClient.fetchJournalistPosts(journalist).data(); // 100, 200, 300

        if (posts.isEmpty()) {
            log.info("외부에서 전달한 게시물이 존재하지 않습니다.");
            return List.of();
        }

        List<String> externalPostIds = posts.stream()
                .map(XPostsResponse.Post::id)
                .toList();

        Set<String> existingExternalPostIds = corePostRepository.findExistingExternalPostIds(externalPostIds);

        List<XPostsResponse.Post> newPosts = posts.stream()
                .filter(post -> !existingExternalPostIds.contains(post.id()))
                .toList();

        if (newPosts.isEmpty()) {
            log.info("이미 모든 게시물이 존재합니다.");
            return List.of();
        }

        return newPosts.stream()
                .map(newPost -> CollectedPost.create(newPost, journalist))
                .toList();
    }

}
