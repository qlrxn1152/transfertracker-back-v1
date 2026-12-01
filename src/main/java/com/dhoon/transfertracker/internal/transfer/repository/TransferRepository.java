package com.dhoon.transfertracker.internal.transfer.repository;

import com.dhoon.transfertracker.internal.transfer.domain.Transfer;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    @Query("""
    SELECT t FROM Transfer t
    JOIN FETCH t.player
    JOIN FETCH t.inTeam
    JOIN FETCH t.outTeam
    WHERE t.id = :transferId
    """)
    Optional<Transfer> findByIdWithDetail(Long transferId);

    @Query("""
    SELECT t FROM Transfer t
    JOIN FETCH t.player p
    JOIN FETCH t.inTeam
    JOIN FETCH t.outTeam 
    WHERE p.id = :playerId
    ORDER BY t.transferDate DESC, t.id DESC
    """)
    List<Transfer> findPlayerTransfersWithDetail(Long playerId);



    @Query("""
    SELECT t FROM Transfer t
    JOIN FETCH t.inTeam it
    JOIN FETCH t.outTeam ot
    WHERE it.id = :inTeamId AND ot.id = :outTeamId AND t.player.id = :playerId AND t.transferDate = :transferDate
    """)
    Optional<Transfer> findTransferWithTeams(Long inTeamId, Long outTeamId, Long playerId, LocalDate transferDate);

    // ====================================================================

    @Query("""
            select t from Transfer t 
                        join fetch t.player p
                        join fetch t.inTeam it
                        join fetch t.outTeam ot
            where it.id in :teamIds
               or ot.id in :teamIds
            order by t.transferDate desc, t.id desc
            """)
    List<Transfer> findRecentByTeamIds(List<Long> teamIds, Pageable pageable);

    @Query("""
            select t from Transfer t 
                        join fetch t.player 
                        join fetch t.inTeam
                        join fetch t.outTeam
            """)
    List<Transfer> findAllWithLazyEntities();


}
