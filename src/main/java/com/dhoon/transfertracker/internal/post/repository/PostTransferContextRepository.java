package com.dhoon.transfertracker.internal.post.repository;
import com.dhoon.transfertracker.internal.post.domain.PostTransferContext;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
public interface PostTransferContextRepository extends JpaRepository<PostTransferContext, Long> {
    List<PostTransferContext> findAllByPostIdInOrderByPostIdAscContextOrderAsc(Collection<Long> postIds);
    List<PostTransferContext> findAllByPostIdOrderByContextOrderAsc(Long postId);
}
