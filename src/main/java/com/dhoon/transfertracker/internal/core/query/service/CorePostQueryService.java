package com.dhoon.transfertracker.internal.core.query.service;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.exception.NotFoundCorePostException;
import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostResponse;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostSliceResponse;
import com.dhoon.transfertracker.internal.core.repository.CorePostRepository;
import com.dhoon.transfertracker.internal.post.exception.NotFoundPostException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CorePostQueryService {

    private final CorePostRepository corePostRepository;

    public CorePostResponse getPost(Long postId) {
        CorePost corePost = corePostRepository.findById(postId)
                .orElseThrow(NotFoundCorePostException::new);

        return CorePostResponse.create(corePost);
    }

    public CorePostSliceResponse getPosts(CorePostSearchCondition condition, int page) {

        PageRequest pageable = PageRequest.of(page, 20);

        Slice<CorePostResponse> slice = corePostRepository.search(condition, pageable)
                .map(CorePostResponse::create);

        return CorePostSliceResponse.create(slice);
    }

}
