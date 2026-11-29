package com.dhoon.transfertracker.internal.team.sync.service;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamItemResponseDto;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncTxService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
@Import(TeamSyncTxService.class)
public class TeamSyncTxServiceIntegrationTest {

    @Autowired
    private TeamSyncTxService txService;

    @Autowired
    private TeamRepository teamRepository;

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }


    @Test
    @DisplayName("두 번째 팀 처리 중 실패하면 첫 번째 팀의 저장도 롤백된다.")
    void syncLeagueTeams_rollbackInsert() {
        // given
        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, ""),
                new TeamSyncData(40L, "Liverpool")
        );

        assertThat(teamRepository.findByApiFootballId(42L)).isEmpty();
        assertThat(teamRepository.findByApiFootballId(49L)).isEmpty();
        assertThat(teamRepository.findByApiFootballId(40L)).isEmpty();

        // when
        assertThatThrownBy(() -> txService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, LeagueCode.EPL))
                .isInstanceOf(IllegalArgumentException.class);

        // then
        assertThat(teamRepository.findByApiFootballId(42L)).isEmpty();
        assertThat(teamRepository.findByApiFootballId(49L)).isEmpty();
        assertThat(teamRepository.findByApiFootballId(40L)).isEmpty();
    }

    @Test
    @DisplayName("동기화 도중 실패하면 기존 팀의 리그 변경도 롤백된다.")
    void syncLeagueTeams_rollbackUpdate() {
        // given
        Team existingTeam = Team.createTeam("testTeam", 123L);
        existingTeam.assignTeamLeague(LeagueCode.LA_LIGA);

        teamRepository.saveAndFlush(existingTeam);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(123L, "testTeam"),
                new TeamSyncData(456L, ""),
                new TeamSyncData(789L, "newTeam")
        );

        try {
            // when
            assertThatThrownBy(() -> txService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, LeagueCode.EPL))
                    .isInstanceOf(IllegalArgumentException.class);

            // then
            Team result = teamRepository.findByApiFootballId(123L)
                    .orElseThrow();

            assertThat(result.getLeagueCode())
                    .isEqualTo(LeagueCode.LA_LIGA);

            assertThat(teamRepository.findByApiFootballId(456L))
                    .isEmpty();

            assertThat(teamRepository.findByApiFootballId(789L))
                    .isEmpty();

        } finally {
            teamRepository.deleteById(existingTeam.getId());
        }
    }

    @Test
    @DisplayName("모든 팀의 동기화에 성공하면 신규 저장과 기존 팀의 리그 변경이 커밋된다.")
    void syncLeagueTeams_success() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        Team existingTeam = Team.createTeam("testTeam", 1001L);
        existingTeam.assignTeamLeague(LeagueCode.LA_LIGA);

        teamRepository.saveAndFlush(existingTeam);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(1001L, "testTeam"),
                new TeamSyncData(1002L, "newTeam1"),
                new TeamSyncData(1003L, "newTeam2")
        );

        try {
            // when
            List<TeamItemResponseDto> response = txService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode);

            // then
            assertThat(response).hasSize(3);

            assertThat(response)
                    .extracting(TeamItemResponseDto::teamName)
                    .containsExactly(
                            "testTeam",
                            "newTeam1",
                            "newTeam2"
                    );

            Team team1 = teamRepository.findByApiFootballId(1001L)
                    .orElseThrow();

            Team team2 = teamRepository.findByApiFootballId(1002L)
                    .orElseThrow();

            Team team3 = teamRepository.findByApiFootballId(1003L)
                    .orElseThrow();

            assertThat(team1.getId())
                    .isEqualTo(existingTeam.getId());

            assertThat(List.of(team1, team2, team3))
                    .extracting(Team::getLeagueCode)
                    .containsOnly(leagueCode);

            assertThat(team2.getTeamName()).isEqualTo("newTeam1");
            assertThat(team3.getTeamName()).isEqualTo("newTeam2");

        } finally {
            List<Team> savedTeams =
                    teamRepository.findAllByApiFootballIdIn(
                            List.of(1001L, 1002L, 1003L)
                    );

            teamRepository.deleteAll(savedTeams);
        }
    }
}
