package com.dhoon.transfertracker.internal.core.sync.service;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.core.sync.dto.response.GeneratedCorePost;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class CorePostSyncTxService {

    private final CorePostRepository corePostRepository;

    public List<Long> syncPost(List<GeneratedCorePost> generatedCorePost) {
        List<CorePost> corePosts = generatedCorePost.stream()
                .map(post -> CorePost.createPost(
                        post.journalist(),
                        post.content(),
                        post.externalPostId(),
                        post.externalPostCreatedAt(),
                        post.transferRelated()
                ))
                .toList();

        corePostRepository.saveAll(corePosts);

        return corePosts.stream()
                .map(CorePost::getId)
                .toList();
    }
}
