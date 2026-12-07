package com.dhoon.transfertracker.internal.post.query.service;

import com.dhoon.transfertracker.internal.post.domain.Post;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import com.dhoon.transfertracker.internal.post.query.dto.request.PostSearchCondition;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostSliceResponse;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostQueryService {

    private final PostRepository postRepository;

    public PostResponse getPost(Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(NotFoundPostException::new);

        return PostResponse.create(post);
    }

    public PostSliceResponse getPosts(PostSearchCondition condition, int page) {

        PageRequest pageable = PageRequest.of(page, 20);

        Slice<PostResponse> slice = postRepository.search(condition, pageable)
                .map(PostResponse::create);

        return PostSliceResponse.create(slice);
    }


}
