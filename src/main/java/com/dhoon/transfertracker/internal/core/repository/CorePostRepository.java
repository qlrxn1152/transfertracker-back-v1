package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CorePostRepository extends JpaRepository<CorePost, Long>, CorePostQueryRepository {

    Optional<CorePost> findByExternalPostId(String externalPostId);

    boolean existsByExternalPostId(String externalPostId);

}
