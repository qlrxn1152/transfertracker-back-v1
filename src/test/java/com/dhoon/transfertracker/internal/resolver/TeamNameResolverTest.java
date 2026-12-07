package com.dhoon.transfertracker.internal.resolver;

import com.dhoon.transfertracker.internal.team.domain.Team;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamNameResolverTest {

    @Mock
    private TeamRepository teamRepository;

    @InjectMocks
    private TeamNameResolver teamNameResolver;


    @Test
    @DisplayName("팀 이름이 null이면 빈 목록을 반환한다")
    void findCandidatesWithNull() {
        // when
        List<Team> result = teamNameResolver.findCandidates(null);

        // then
        assertThat(result).isEmpty();

        verifyNoInteractions(teamRepository);
    }


    @Test
    @DisplayName("팀 이름이 빈 문자열이면 빈 목록을 반환한다")
    void findCandidatesWithEmptyName() {
        // when
        List<Team> result = teamNameResolver.findCandidates("");

        // then
        assertThat(result).isEmpty();

        verifyNoInteractions(teamRepository);
    }


    @Test
    @DisplayName("팀 이름이 공백 문자열이면 빈 목록을 반환한다")
    void findCandidatesWithBlankName() {
        // when
        List<Team> result = teamNameResolver.findCandidates("   ");

        // then
        assertThat(result).isEmpty();

        verifyNoInteractions(teamRepository);
    }


    @Test
    @DisplayName("정확하게 일치하는 팀이 존재하면 해당 팀을 반환한다")
    void findExactMatch() {
        // given
        Team team = Team.createTeam("Arsenal", 100L);

        when(teamRepository.findAllByAnyDisplayName("Arsenal"))
                .thenReturn(List.of(team));

        // when
        List<Team> result =
                teamNameResolver.findCandidates("Arsenal");

        // then
        assertThat(result).containsExactly(team);

        verify(teamRepository)
                .findAllByAnyDisplayName("Arsenal");

        verify(teamRepository, never())
                .findAllByAliasKey(anyString());

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("정확하게 일치하는 팀이 여러 개라면 모든 후보를 반환한다")
    void findMultipleExactMatches() {
        // given
        Team team1 = Team.createTeam("United", 100L);
        Team team2 = Team.createTeam("United", 200L);

        when(teamRepository.findAllByAnyDisplayName("United"))
                .thenReturn(List.of(team1, team2));

        // when
        List<Team> result =
                teamNameResolver.findCandidates("United");

        // then
        assertThat(result)
                .containsExactlyInAnyOrder(team1, team2);

        verify(teamRepository)
                .findAllByAnyDisplayName("United");

        verify(teamRepository, never())
                .findAllByAliasKey(anyString());

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("팀 이름의 앞뒤 공백을 제거하고 검색한다")
    void findCandidatesWithStrippedName() {
        // given
        Team team = Team.createTeam("Arsenal", 100L);

        when(teamRepository.findAllByAnyDisplayName("Arsenal"))
                .thenReturn(List.of(team));

        // when
        List<Team> result =
                teamNameResolver.findCandidates("  Arsenal  ");

        // then
        assertThat(result).containsExactly(team);

        verify(teamRepository)
                .findAllByAnyDisplayName("Arsenal");

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("정확하게 일치하는 팀이 없으면 Alias로 검색한다")
    void findAliasMatch() {
        // given
        Team team = Team.createTeam(
                "Paris Saint Germain",
                100L
        );

        when(teamRepository.findAllByAnyDisplayName("PSG"))
                .thenReturn(List.of());

        when(teamRepository.findAllByAliasKey("psg"))
                .thenReturn(List.of(team));

        // when
        List<Team> result =
                teamNameResolver.findCandidates("PSG");

        // then
        assertThat(result).containsExactly(team);

        var inOrder = inOrder(teamRepository);

        inOrder.verify(teamRepository)
                .findAllByAnyDisplayName("PSG");

        inOrder.verify(teamRepository)
                .findAllByAliasKey("psg");

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("동일한 Alias를 가진 팀이 여러 개라면 모든 후보를 반환한다")
    void findMultipleAliasMatches() {
        // given
        Team team1 = Team.createTeam(
                "Manchester United",
                100L
        );

        Team team2 = Team.createTeam(
                "Newcastle United",
                200L
        );

        when(teamRepository.findAllByAnyDisplayName("United"))
                .thenReturn(List.of());

        when(teamRepository.findAllByAliasKey("united"))
                .thenReturn(List.of(team1, team2));

        // when
        List<Team> result =
                teamNameResolver.findCandidates("United");

        // then
        assertThat(result)
                .containsExactlyInAnyOrder(team1, team2);

        verify(teamRepository)
                .findAllByAnyDisplayName("United");

        verify(teamRepository)
                .findAllByAliasKey("united");

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("정규화된 이름이 빈 문자열이면 Alias 검색을 수행하지 않는다")
    void findCandidatesWithEmptyNormalizedName() {
        // given
        when(teamRepository.findAllByAnyDisplayName("---"))
                .thenReturn(List.of());

        // when
        List<Team> result =
                teamNameResolver.findCandidates("---");

        // then
        assertThat(result).isEmpty();

        verify(teamRepository)
                .findAllByAnyDisplayName("---");

        verify(teamRepository, never())
                .findAllByAliasKey(anyString());

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("Alias 검색에 실패하면 하이픈을 공백으로 변환하여 검색한다")
    void findCandidatesWithSpacedName() {
        // given
        Team team = Team.createTeam(
                "Paris Saint Germain",
                100L
        );

        when(teamRepository.findAllByAnyDisplayName(
                "Paris Saint-Germain"
        )).thenReturn(List.of());

        when(teamRepository.findAllByAliasKey(
                "parissaintgermain"
        )).thenReturn(List.of());

        when(teamRepository.findAllByAnyDisplayName(
                "Paris Saint Germain"
        )).thenReturn(List.of(team));

        // when
        List<Team> result =
                teamNameResolver.findCandidates(
                        "Paris Saint-Germain"
                );

        // then
        assertThat(result).containsExactly(team);

        var inOrder = inOrder(teamRepository);

        inOrder.verify(teamRepository)
                .findAllByAnyDisplayName("Paris Saint-Germain");

        inOrder.verify(teamRepository)
                .findAllByAliasKey("parissaintgermain");

        inOrder.verify(teamRepository)
                .findAllByAnyDisplayName("Paris Saint Germain");

        verifyNoMoreInteractions(teamRepository);
    }


    @Test
    @DisplayName("일치하는 팀과 Alias가 없으면 빈 목록을 반환한다")
    void findCandidatesWithoutMatch() {
        // given
        when(teamRepository.findAllByAnyDisplayName("Unknown"))
                .thenReturn(List.of());

        when(teamRepository.findAllByAliasKey("unknown"))
                .thenReturn(List.of());

        // when
        List<Team> result =
                teamNameResolver.findCandidates("Unknown");

        // then
        assertThat(result).isEmpty();

        verify(teamRepository)
                .findAllByAnyDisplayName("Unknown");

        verify(teamRepository)
                .findAllByAliasKey("unknown");

        verifyNoMoreInteractions(teamRepository);
    }
}