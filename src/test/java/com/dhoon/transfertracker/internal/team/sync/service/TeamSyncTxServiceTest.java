package com.dhoon.transfertracker.internal.team.sync.service;

import com.dhoon.transfertracker.external.football.dto.response.ApiFootballTeamResponse;
import com.dhoon.transfertracker.internal.team.domain.LeagueCode;
import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.query.dto.response.record.TeamItemResponseDto;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.team.sync.dto.record.TeamSyncData;
import com.dhoon.transfertracker.internal.team.sync.dto.response.TeamSaveResponseDto;
import com.dhoon.transfertracker.internal.team.sync.service.impl.TeamSyncTxService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;


import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;

@Slf4j
@ExtendWith(MockitoExtension.class)
public class TeamSyncTxServiceTest {

    @Mock
    private TeamRepository teamRepository;

    @InjectMocks
    private TeamSyncTxService teamSyncTxService;

    @Test
    @DisplayName(value = "해당 팀이 존재하는경우, 해당 팀을 조회 후 반환한다.")
    void getOrCreateTeam_success() throws Exception {
        // given
        Team team = Team.createTeam("testTeam", 123L);

        given(teamRepository.findByApiFootballId(123L))
                .willReturn(Optional.of(team));

        // when
        TeamSaveResponseDto response = teamSyncTxService.getOrCreateTeamResponse(new TeamSyncData(123L, "diffTeam"));

        // then
        assertThat(response.getTeamName()).isEqualTo("testTeam");
        assertThat(response.getTeamAPIId()).isEqualTo(123L);
        assertThat(team.getTeamName()).isEqualTo("testTeam");

        verify(teamRepository).findByApiFootballId(123L);
        verify(teamRepository, never()).save(any(Team.class));
    }

    @Test
    @DisplayName(value = "해당 팀이 존재하지 않는경우, 팀을 생성해서 저장한 이후 반환한다.")
    void getOrCreateTeam_success_notExistTeam() throws Exception {
        // given
        given(teamRepository.findByApiFootballId(123L))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> invocation.getArgument(0));
        // when
        TeamSaveResponseDto response = teamSyncTxService.getOrCreateTeamResponse(new TeamSyncData(123L, "testTeam"));

        ArgumentCaptor<Team> captor = ArgumentCaptor.forClass(Team.class);

        // then
        assertThat(response.getTeamName()).isEqualTo("testTeam");
        assertThat(response.getTeamAPIId()).isEqualTo(123L);

        verify(teamRepository).findByApiFootballId(123L);
        verify(teamRepository).save(captor.capture());

        Team savedTeam = captor.getValue();

        assertThat(savedTeam.getApiFootballId()).isEqualTo(123L);
        assertThat(savedTeam.getTeamName()).isEqualTo("testTeam");
    }


    // =================================== //

    @Test
    @DisplayName("모든 팀이 존재하면 신규 저장하지 않고 기존 팀에 리그를 할당한다.")
    void getOrCreateTeamAndAssignLeagueResponse_existingTeams() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        Team team1 = Team.createTeam("Arsenal", 42L);
        Team team2 = Team.createTeam("Chelsea", 49L);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea")
        );

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team1));

        given(teamRepository.findByApiFootballId(49L))
                .willReturn(Optional.of(team2));

        // when
        List<TeamItemResponseDto> response = teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode);

        // then
        assertThat(response).hasSize(2);

        assertThat(response)
                .extracting(TeamItemResponseDto::teamName)
                .containsExactly("Arsenal", "Chelsea");

        assertThat(team1.getLeagueCode()).isEqualTo(leagueCode);
        assertThat(team2.getLeagueCode()).isEqualTo(leagueCode);

        verify(teamRepository).findByApiFootballId(42L);
        verify(teamRepository).findByApiFootballId(49L);

        verify(teamRepository, never()).save(any(Team.class));
    }

    @Test
    @DisplayName("모든 팀이 존재하지 않으면 신규 생성 및 저장하고 리그를 할당한다.")
    void getOrCreateTeamAndAssignLeagueResponse_newTeams() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea")
        );

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.empty());

        given(teamRepository.findByApiFootballId(49L))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        ArgumentCaptor<Team> captor =
                ArgumentCaptor.forClass(Team.class);

        // when
        List<TeamItemResponseDto> response = teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode);

        // then
        assertThat(response).hasSize(2);

        assertThat(response)
                .extracting(TeamItemResponseDto::teamName)
                .containsExactly("Arsenal", "Chelsea");

        verify(teamRepository).findByApiFootballId(42L);
        verify(teamRepository).findByApiFootballId(49L);

        verify(teamRepository, times(2)).save(captor.capture());

        List<Team> savedTeams = captor.getAllValues();

        assertThat(savedTeams).hasSize(2);

        assertThat(savedTeams)
                .extracting(Team::getApiFootballId)
                .containsExactly(42L, 49L);

        assertThat(savedTeams)
                .extracting(Team::getTeamName)
                .containsExactly("Arsenal", "Chelsea");

        assertThat(savedTeams)
                .extracting(Team::getLeagueCode)
                .containsOnly(leagueCode);
    }

    @Test
    @DisplayName("기존 팀과 신규 팀이 섞여 있으면 신규 팀만 저장하고 모든 팀에 리그를 할당한다.")
    void getOrCreateTeamAndAssignLeagueResponse_mixedTeams() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        Team existingTeam = Team.createTeam("Arsenal", 42L);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea")
        );

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(existingTeam));

        given(teamRepository.findByApiFootballId(49L))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        ArgumentCaptor<Team> captor =
                ArgumentCaptor.forClass(Team.class);

        // when
        List<TeamItemResponseDto> response = teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode);

        // then
        assertThat(response).hasSize(2);

        assertThat(response)
                .extracting(TeamItemResponseDto::teamName)
                .containsExactly("Arsenal", "Chelsea");

        verify(teamRepository).findByApiFootballId(42L);
        verify(teamRepository).findByApiFootballId(49L);

        verify(teamRepository).save(captor.capture());

        Team savedTeam = captor.getValue();

        assertThat(savedTeam.getApiFootballId()).isEqualTo(49L);
        assertThat(savedTeam.getTeamName()).isEqualTo("Chelsea");

        assertThat(existingTeam.getLeagueCode()).isEqualTo(leagueCode);
        assertThat(savedTeam.getLeagueCode()).isEqualTo(leagueCode);
    }

    @Test
    @DisplayName("기존 팀의 소속 리그가 다르면 요청한 리그로 변경한다.")
    void getOrCreateTeamAndAssignLeagueResponse_changeLeague() {
        // given
        Team team = Team.createTeam("testTeam", 123L);

        team.assignTeamLeague(LeagueCode.LA_LIGA);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(123L, "testTeam")
        );

        given(teamRepository.findByApiFootballId(123L))
                .willReturn(Optional.of(team));

        // when
        List<TeamItemResponseDto> response = teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, LeagueCode.EPL);

        // then
        assertThat(response).hasSize(1);

        assertThat(response.getFirst().teamName()).isEqualTo("testTeam");

        assertThat(team.getLeagueCode()).isEqualTo(LeagueCode.EPL);

        verify(teamRepository).findByApiFootballId(123L);
        verify(teamRepository, never()).save(any(Team.class));
    }

    @Test
    @DisplayName("이미 동일한 리그에 속한 팀이면 기존 상태를 유지한다.")
    void getOrCreateTeamAndAssignLeagueResponse_sameLeague() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        Team team = Team.createTeam("Arsenal", 42L);

        team.assignTeamLeague(leagueCode);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal")
        );

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team));

        // when
        List<TeamItemResponseDto> response = teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode);

        // then
        assertThat(response).hasSize(1);

        assertThat(response.getFirst().teamName()).isEqualTo("Arsenal");

        assertThat(team.getLeagueCode()).isEqualTo(LeagueCode.EPL);
        assertThat(team.getTeamName()).isEqualTo("Arsenal");
        assertThat(team.getApiFootballId()).isEqualTo(42L);

        verify(teamRepository).findByApiFootballId(42L);

        verify(teamRepository, never()).save(any(Team.class));
    }

    @Test
    @DisplayName("팀 조회 중 예외가 발생하면 예외를 전파하고 나머지 팀을 처리하지 않는다.")
    void getOrCreateTeamAndAssignLeagueResponse_findFailure() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        Team team1 = Team.createTeam("Arsenal", 42L);

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea"),
                new TeamSyncData(40L, "Liverpool")
        );

        DataAccessResourceFailureException exception = new DataAccessResourceFailureException("DB 조회 실패");

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.of(team1));

        given(teamRepository.findByApiFootballId(49L))
                .willThrow(exception);

        // when && then
        assertThatThrownBy(() -> teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode))
                .isSameAs(exception);

        verify(teamRepository).findByApiFootballId(42L);
        verify(teamRepository).findByApiFootballId(49L);

        verify(teamRepository, never()).findByApiFootballId(40L);
        verify(teamRepository, never()).save(any(Team.class));
    }

    @Test
    @DisplayName("팀 저장 중 예외가 발생하면 예외를 전파하고 이후 팀의 동기화를 중단한다.")
    void getOrCreateTeamAndAssignLeagueResponse_saveFailure() {
        // given
        LeagueCode leagueCode = LeagueCode.EPL;

        List<TeamSyncData> syncDatas = List.of(
                new TeamSyncData(42L, "Arsenal"),
                new TeamSyncData(49L, "Chelsea"),
                new TeamSyncData(40L, "Liverpool")
        );

        DataIntegrityViolationException exception = new DataIntegrityViolationException("팀 저장 실패");

        given(teamRepository.findByApiFootballId(42L))
                .willReturn(Optional.empty());

        given(teamRepository.findByApiFootballId(49L))
                .willReturn(Optional.empty());

        given(teamRepository.save(any(Team.class)))
                .willAnswer(invocation -> {
                    Team team = invocation.getArgument(0);

                    if (team.getApiFootballId().equals(49L)) {
                        throw exception;
                    }

                    return team;
                });

        // when && then
        assertThatThrownBy(() -> teamSyncTxService.getOrCreateTeamAndAssignLeagueResponse(syncDatas, leagueCode))
                .isSameAs(exception);

        verify(teamRepository).findByApiFootballId(42L);
        verify(teamRepository).findByApiFootballId(49L);

        verify(teamRepository, times(2)).save(any(Team.class));

        verify(teamRepository, never()).findByApiFootballId(40L);
    }






}
