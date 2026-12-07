package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.PostPlayer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PostPlayerRepository extends JpaRepository<PostPlayer, Long> {


    @Query("""
            SELECT pp FROM PostPlayer pp
            JOIN FETCH pp.player
            WHERE pp.post.id = :postId
            ORDER BY pp.id ASC
            """)
    List<PostPlayer> findAllByPostId(Long postId);

    @Query("""
    SELECT pp FROM PostPlayer pp
    JOIN FETCH pp.player
    WHERE pp.post.id IN :postIds
    ORDER BY pp.id ASC
    """)
    List<PostPlayer> findAllByPostIds(Collection<Long> postIds);

    // ========================================================= //

    @Query(
            value = """
        select pp from PostPlayer pp
        join fetch pp.player
        join fetch pp.post
        where pp.player.id = :playerId
        order by pp.postCreatedAt desc, fk(pp.post) desc
        """,
            countQuery = """
        select count(pp)
        from PostPlayer pp
        where pp.player.id = :playerId
        """
    )
    Page<PostPlayer> findAllByPlayerId(Long playerId, Pageable pageable);



}
