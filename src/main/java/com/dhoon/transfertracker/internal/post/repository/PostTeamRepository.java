package com.dhoon.transfertracker.internal.post.repository;

import com.dhoon.transfertracker.internal.post.domain.PostTeam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PostTeamRepository extends JpaRepository<PostTeam, Long> {

    @Query("""
            SELECT pt FROM PostTeam pt
            JOIN FETCH pt.team
            WHERE pt.post.id = :postId
            ORDER BY pt.id ASC
            """)
    List<PostTeam> findAllByPostId(Long postId);

    @Query("""
    SELECT pt FROM PostTeam pt
    JOIN FETCH pt.team
    WHERE pt.post.id IN :postIds
    ORDER BY pt.id ASC
    """)
    List<PostTeam> findAllByPostIds(Collection<Long> postIds);





    // =============================================================== //
    @Query(
            value = """
        select pt from PostTeam pt
        join fetch pt.team
        join fetch pt.post
        where pt.team.id = :teamId
        order by pt.postCreatedAt desc, fk(pt.post) desc
        """,
            countQuery = """
        select count(pt)
        from PostTeam pt
        where pt.team.id = :teamId
        """
    )
    Page<PostTeam> findAllByTeamId(Long teamId, Pageable pageable);


    boolean existsByPostId(Long postId);



    @Query("""
            select pt from PostTeam pt
            join fetch pt.team
            where pt.post.id in :postIds
            order by pt.id asc
            """)
    Optional<PostTeam> findByTeamIdAndPostId(Long teamId, Long postId);
}
