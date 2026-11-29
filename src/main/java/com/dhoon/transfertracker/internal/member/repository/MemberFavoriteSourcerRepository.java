package com.dhoon.transfertracker.internal.member.repository;

import com.dhoon.transfertracker.internal.member.domain.MemberFavoriteSourcer;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MemberFavoriteSourcerRepository extends JpaRepository<MemberFavoriteSourcer, Long> {

    Optional<MemberFavoriteSourcer> findByMemberIdAndJournalist(Long memberId, PostJournalist journalist);

    List<MemberFavoriteSourcer> findAllByMemberId(Long memberId);

    List<MemberFavoriteSourcer> findAllByMemberIdAndJournalist(Long memberId, PostJournalist journalist);

    @Query("select f from MemberFavoriteSourcer f join fetch f.member where f.journalist = :journalist")
    List<MemberFavoriteSourcer> findAllByJournalist(@Param("journalist") PostJournalist journalist);
}
