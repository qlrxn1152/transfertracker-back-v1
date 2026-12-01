package com.dhoon.transfertracker.internal.transfer.domain;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferDateException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferPlayerException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferTeamException;
import com.dhoon.transfertracker.internal.transfer.exception.InvalidTransferTypeException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

class TransferTest {

    private Player player;
    private Team inTeam;
    private Team outTeam;
    private static final String TRANSFER_TYPE = "Loan";
    private static final LocalDate TRANSFER_DATE = LocalDate.of(2026, 7, 1);

    @BeforeEach
    void setUp() {
        player = Player.createPlayer("Saka", 100L);

        inTeam = Team.createTeam("Chelsea", 49L);
        outTeam = Team.createTeam("Arsenal", 42L);
    }


    // =========================================
    // 정상 생성
    // =========================================

    @Test
    @DisplayName("유효한 이적 정보를 기반으로 Transfer를 생성한다")
    void createTransfer_success() {

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getId()).isNull();
        assertThat(transfer.getPlayer()).isSameAs(player);
        assertThat(transfer.getInTeam()).isSameAs(inTeam);
        assertThat(transfer.getOutTeam()).isSameAs(outTeam);
        assertThat(transfer.getTransferType()).isEqualTo(TRANSFER_TYPE);
        assertThat(transfer.getTransferDate()).isEqualTo(TRANSFER_DATE);
    }


    // =========================================
    // Player 검증
    // =========================================

    @Test
    @DisplayName("Player가 null이면 Transfer를 생성할 수 없다")
    void createTransfer_nullPlayer() {

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        null,
                        inTeam,
                        outTeam,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferPlayerException.class);
    }


    // =========================================
    // Team 검증
    // =========================================

    @Test
    @DisplayName("영입 팀이 null이면 Transfer를 생성할 수 없다")
    void createTransfer_nullInTeam() {

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        null,
                        outTeam,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTeamException.class);
    }


    @Test
    @DisplayName("방출 팀이 null이면 Transfer를 생성할 수 없다")
    void createTransfer_nullOutTeam() {

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        inTeam,
                        null,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTeamException.class);
    }


    @Test
    @DisplayName("국가대표팀은 영입 팀이 될 수 없다")
    void createTransfer_nationalInTeam() {

        // given
        Team nationalTeam =
                Team.createTeam("England", 10L);

        nationalTeam.updateTeamMetadata("England", true);

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        nationalTeam,
                        outTeam,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTeamException.class);
    }


    @Test
    @DisplayName("국가대표팀은 방출 팀이 될 수 없다")
    void createTransfer_nationalOutTeam() {

        // given
        Team nationalTeam =
                Team.createTeam("England", 10L);

        nationalTeam.updateTeamMetadata("England", true);

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        inTeam,
                        nationalTeam,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTeamException.class);
    }


    @Test
    @DisplayName("국가대표팀이 아닌 두 클럽 간 이적은 허용한다")
    void createTransfer_clubTeams() {

        // given
        inTeam.updateTeamMetadata("England", false);
        outTeam.updateTeamMetadata("England", false);

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getInTeam()).isSameAs(inTeam);
        assertThat(transfer.getOutTeam()).isSameAs(outTeam);
    }


    @Test
    @DisplayName("국가대표팀 여부가 확인되지 않은 팀도 이적을 허용한다")
    void createTransfer_unknownNationalStatus() {

        // given
        inTeam = Team.createTeam("Chelsea", 49L);
        outTeam = Team.createTeam("Arsenal", 42L);

        assertThat(inTeam.getNational()).isNull();
        assertThat(outTeam.getNational()).isNull();

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getInTeam()).isSameAs(inTeam);
        assertThat(transfer.getOutTeam()).isSameAs(outTeam);
    }


    @Test
    @DisplayName("동일한 Team 객체 간 이적은 허용하지 않는다")
    void createTransfer_sameTeamInstance() {

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        inTeam,
                        inTeam,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTeamException.class);
    }


    @Test
    @DisplayName("서로 다른 객체라도 API ID가 동일하면 이적을 허용하지 않는다")
    void createTransfer_sameTeamApiId() {

        // given
        Team anotherTeam =
                Team.createTeam("Chelsea FC", 49L);

        assertThat(anotherTeam).isNotSameAs(inTeam);

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        inTeam,
                        anotherTeam,
                        TRANSFER_TYPE,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTeamException.class);
    }


    @Test
    @DisplayName("팀 이름이 같더라도 API ID가 다르면 이적을 허용한다")
    void createTransfer_sameNameButDifferentApiId() {

        // given
        Team team1 = Team.createTeam("United", 100L);
        Team team2 = Team.createTeam("United", 200L);

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                team1,
                team2,
                TRANSFER_TYPE,
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getInTeam()).isSameAs(team1);
        assertThat(transfer.getOutTeam()).isSameAs(team2);
    }


    // =========================================
    // TransferType 검증
    // =========================================

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ",
            "   ",
            "\t",
            "\n",
            "null",
            "NULL",
            "Null",
            " null "
    })
    @DisplayName("유효하지 않은 이적 유형으로 Transfer를 생성할 수 없다")
    void createTransfer_invalidTransferType(String transferType) {

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        inTeam,
                        outTeam,
                        transferType,
                        TRANSFER_DATE
                )
        ).isInstanceOf(InvalidTransferTypeException.class);
    }


    @ParameterizedTest
    @ValueSource(strings = {
            "Loan",
            "Free",
            "N/A",
            "€ 50M",
            "€ 100M"
    })
    @DisplayName("유효한 이적 유형은 원래 값을 유지한다")
    void createTransfer_validTransferType(String transferType) {

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                transferType,
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getTransferType())
                .isEqualTo(transferType);
    }


    @Test
    @DisplayName("이적 유형의 앞뒤 공백을 제거한다")
    void createTransfer_normalizeTransferType() {

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "  Loan  ",
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getTransferType())
                .isEqualTo("Loan");
    }


    @Test
    @DisplayName("이적 유형의 내부 공백은 유지한다")
    void createTransfer_preserveInternalWhitespace() {

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                "  € 50M  ",
                TRANSFER_DATE
        );

        // then
        assertThat(transfer.getTransferType())
                .isEqualTo("€ 50M");
    }


    // =========================================
    // TransferDate 검증
    // =========================================

    @Test
    @DisplayName("이적 날짜가 null이면 Transfer를 생성할 수 없다")
    void createTransfer_nullTransferDate() {

        // when & then
        assertThatThrownBy(() ->
                Transfer.createTransfer(
                        player,
                        inTeam,
                        outTeam,
                        TRANSFER_TYPE,
                        null
                )
        ).isInstanceOf(InvalidTransferDateException.class);
    }


    @Test
    @DisplayName("과거 이적 날짜를 허용한다")
    void createTransfer_pastTransferDate() {

        // given
        LocalDate pastDate =
                LocalDate.now().minusYears(1);

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                pastDate
        );

        // then
        assertThat(transfer.getTransferDate())
                .isEqualTo(pastDate);
    }


    @Test
    @DisplayName("오늘 이적 날짜를 허용한다")
    void createTransfer_todayTransferDate() {

        // given
        LocalDate today = LocalDate.now();

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                today
        );

        // then
        assertThat(transfer.getTransferDate())
                .isEqualTo(today);
    }


    @Test
    @DisplayName("미래에 예정된 이적 날짜를 허용한다")
    void createTransfer_futureTransferDate() {

        // given
        LocalDate futureDate =
                LocalDate.now().plusYears(1);

        // when
        Transfer transfer = Transfer.createTransfer(
                player,
                inTeam,
                outTeam,
                TRANSFER_TYPE,
                futureDate
        );

        // then
        assertThat(transfer.getTransferDate())
                .isEqualTo(futureDate);
    }
}