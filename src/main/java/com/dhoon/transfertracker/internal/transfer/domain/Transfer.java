package com.dhoon.transfertracker.internal.transfer.domain;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferDateException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferPlayerException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferTeamException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferTypeException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        indexes = @Index(name = "idx_transfer_transfer_date", columnList = "transfer_date"),
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_transfer", columnNames = {"player_id", "in_team_id", "out_team_id", "transfer_date"})
        }
)
public class Transfer {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transfer_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "in_team_id", nullable = false)
    private Team inTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "out_team_id", nullable = false)
    private Team outTeam;

    @Column(name = "transfer_type", nullable = false)
    private String transferType; // 이후 ENUM 교체 필요.

    @Column(name = "transfer_date", nullable = false)
    private LocalDate transferDate;

    public static Transfer createTransfer(Player player, Team inTeam, Team outTeam, String transferType, LocalDate transferDate) {
        validatePlayer(player);
        validateTeam(inTeam, outTeam);
        validateTransferType(transferType);
        validateTransferDate(transferDate);

        return new Transfer(player, inTeam, outTeam, normalizeTransferType(transferType), transferDate);
    }


    // ============================================


    private static void validatePlayer(Player player) {
        if (player == null) {
            throw new InvalidTransferPlayerException();
        }
    }

    private static void validateTeam(Team inTeam, Team outTeam) {
        if (inTeam == null || outTeam == null) {
            throw new InvalidTransferTeamException();
        }

        if ( Boolean.TRUE.equals(inTeam.getNational()) || Boolean.TRUE.equals(outTeam.getNational())) {
            throw new InvalidTransferTeamException();
        }

        if (Objects.equals(inTeam.getApiFootballId(), outTeam.getApiFootballId())) {
            throw new InvalidTransferTeamException();
        }


    }

    private static void validateTransferType(String transferType) {
        if (transferType == null || transferType.isBlank() || transferType.strip().equalsIgnoreCase("null")) {
            throw new InvalidTransferTypeException();
        }
    }

    private static void validateTransferDate(LocalDate transferDate) {
        if ( transferDate == null) {
            throw new InvalidTransferDateException();
        }
    }

    private static String normalizeTransferType(String transferType) {
        return transferType.strip();
    }



    private Transfer(Player player, Team inTeam, Team outTeam, String transferType, LocalDate transferDate) {
        this.player = player;
        this.inTeam = inTeam;
        this.outTeam = outTeam;
        this.transferType = transferType;
        this.transferDate = transferDate;
    }







}
