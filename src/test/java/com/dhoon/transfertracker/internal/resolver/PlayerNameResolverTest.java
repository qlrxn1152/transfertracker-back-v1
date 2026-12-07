package com.dhoon.transfertracker.internal.resolver;

import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerNameResolverTest {

    @Mock
    private PlayerRepository playerRepository;

    @InjectMocks
    private PlayerNameResolver playerNameResolver;


    @Test
    @DisplayName("선수 이름이 null이면 빈 목록을 반환한다")
    void findCandidatesWithNull() {
        // when
        List<Player> result =
                playerNameResolver.findCandidates(null);

        // then
        assertThat(result).isEmpty();

        verifyNoInteractions(playerRepository);
    }


    @Test
    @DisplayName("선수 이름이 빈 문자열이면 빈 목록을 반환한다")
    void findCandidatesWithEmptyName() {
        // when
        List<Player> result =
                playerNameResolver.findCandidates("");

        // then
        assertThat(result).isEmpty();

        verifyNoInteractions(playerRepository);
    }


    @Test
    @DisplayName("선수 이름이 공백이면 빈 목록을 반환한다")
    void findCandidatesWithBlankName() {
        // when
        List<Player> result =
                playerNameResolver.findCandidates("   ");

        // then
        assertThat(result).isEmpty();

        verifyNoInteractions(playerRepository);
    }


    @Test
    @DisplayName("정확하게 일치하는 선수가 존재하면 해당 선수를 반환한다")
    void findExactMatch() {
        // given
        Player player =
                Player.createPlayer("Alexander Isak", 100L);

        when(playerRepository.findAllByAnyDisplayName("Alexander Isak"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Alexander Isak");

        // then
        assertThat(result).containsExactly(player);

        verify(playerRepository)
                .findAllByAnyDisplayName("Alexander Isak");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("정확하게 일치하는 선수가 여러 명이면 모든 후보를 반환한다")
    void findMultipleExactMatches() {
        // given
        Player player1 =
                Player.createPlayer("Joao Pedro", 100L);

        Player player2 =
                Player.createPlayer("Joao Pedro", 200L);

        when(playerRepository.findAllByAnyDisplayName("Joao Pedro"))
                .thenReturn(List.of(player1, player2));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Joao Pedro");

        // then
        assertThat(result)
                .containsExactlyInAnyOrder(player1, player2);

        verify(playerRepository)
                .findAllByAnyDisplayName("Joao Pedro");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("선수 이름의 앞뒤 공백을 제거하고 검색한다")
    void findCandidatesWithStrippedName() {
        // given
        Player player =
                Player.createPlayer("Harry Kane", 100L);

        when(playerRepository.findAllByAnyDisplayName("Harry Kane"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("  Harry Kane  ");

        // then
        assertThat(result).containsExactly(player);

        verify(playerRepository)
                .findAllByAnyDisplayName("Harry Kane");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("정확한 이름으로 검색하지 못하면 Alias로 검색한다")
    void findAliasMatch() {
        // given
        Player player =
                Player.createPlayer("A. Isak", 100L);

        when(playerRepository.findAllByAnyDisplayName("Alexander Isak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("alexanderisak"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Alexander Isak");

        // then
        assertThat(result).containsExactly(player);

        var inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("Alexander Isak");

        inOrder.verify(playerRepository)
                .findAllByAliasKey("alexanderisak");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("동일한 Alias를 가진 선수가 여러 명이면 모든 후보를 반환한다")
    void findMultipleAliasMatches() {
        // given
        Player player1 =
                Player.createPlayer("J. Pedro", 100L);

        Player player2 =
                Player.createPlayer("J. Pedro", 200L);

        when(playerRepository.findAllByAnyDisplayName("Joao Pedro"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("joaopedro"))
                .thenReturn(List.of(player1, player2));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Joao Pedro");

        // then
        assertThat(result)
                .containsExactlyInAnyOrder(player1, player2);

        verify(playerRepository)
                .findAllByAnyDisplayName("Joao Pedro");

        verify(playerRepository)
                .findAllByAliasKey("joaopedro");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("정규화된 이름이 빈 문자열이면 추가 검색을 수행하지 않는다")
    void findCandidatesWithEmptyNormalizedName() {
        // given
        when(playerRepository.findAllByAnyDisplayName("---"))
                .thenReturn(List.of());

        // when
        List<Player> result =
                playerNameResolver.findCandidates("---");

        // then
        assertThat(result).isEmpty();

        verify(playerRepository)
                .findAllByAnyDisplayName("---");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("Alias 검색에 실패하면 축약형 이름으로 검색한다")
    void findAbbreviatedMatch() {
        // given
        Player player =
                Player.createPlayer("A. Isak", 100L);

        when(playerRepository.findAllByAnyDisplayName("Alexander Isak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("alexanderisak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAnyDisplayName("A. Isak"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Alexander Isak");

        // then
        assertThat(result).containsExactly(player);

        var inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("Alexander Isak");

        inOrder.verify(playerRepository)
                .findAllByAliasKey("alexanderisak");

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("A. Isak");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("축약형 이름에 해당하는 선수가 여러 명이면 모든 후보를 반환한다")
    void findMultipleAbbreviatedMatches() {
        // given
        Player player1 =
                Player.createPlayer("J. Pedro", 100L);

        Player player2 =
                Player.createPlayer("J. Pedro", 200L);

        when(playerRepository.findAllByAnyDisplayName("Joao Pedro"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("joaopedro"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAnyDisplayName("J. Pedro"))
                .thenReturn(List.of(player1, player2));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Joao Pedro");

        // then
        assertThat(result)
                .containsExactlyInAnyOrder(player1, player2);

        verify(playerRepository)
                .findAllByAnyDisplayName("Joao Pedro");

        verify(playerRepository)
                .findAllByAliasKey("joaopedro");

        verify(playerRepository)
                .findAllByAnyDisplayName("J. Pedro");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("축약형 이름으로 검색하지 못하면 축약형 Alias로 검색한다")
    void findAbbreviatedAliasMatch() {
        // given
        Player player =
                Player.createPlayer("A. Isak", 100L);

        when(playerRepository.findAllByAnyDisplayName("Alexander Isak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("alexanderisak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAnyDisplayName("A. Isak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("aisak"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Alexander Isak");

        // then
        assertThat(result).containsExactly(player);

        var inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("Alexander Isak");

        inOrder.verify(playerRepository)
                .findAllByAliasKey("alexanderisak");

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("A. Isak");

        inOrder.verify(playerRepository)
                .findAllByAliasKey("aisak");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("이미 축약된 이름은 다시 축약하지 않는다")
    void findCandidatesWithAlreadyAbbreviatedName() {
        // given
        when(playerRepository.findAllByAnyDisplayName("A. Isak"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("aisak"))
                .thenReturn(List.of());

        // when
        List<Player> result =
                playerNameResolver.findCandidates("A. Isak");

        // then
        assertThat(result).isEmpty();

        verify(playerRepository)
                .findAllByAnyDisplayName("A. Isak");

        verify(playerRepository)
                .findAllByAliasKey("aisak");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("세 단어 이상의 이름은 축약하지 않는다")
    void findCandidatesWithMultipleWordName() {
        // given
        when(playerRepository.findAllByAnyDisplayName("Lionel Andres Messi"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("lionelandresmessi"))
                .thenReturn(List.of());

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Lionel Andres Messi");

        // then
        assertThat(result).isEmpty();

        verify(playerRepository)
                .findAllByAnyDisplayName("Lionel Andres Messi");

        verify(playerRepository)
                .findAllByAliasKey("lionelandresmessi");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("한국어 이름은 축약하지 않는다")
    void findCandidatesWithKoreanName() {
        // given
        String name = "손흥민";

        String normalizedName =
                com.dhoon.transfertracker.etc.mapping
                        .EntityNameNormalizer.normalize(name);

        when(playerRepository.findAllByAnyDisplayName(name))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey(normalizedName))
                .thenReturn(List.of());

        // when
        List<Player> result =
                playerNameResolver.findCandidates(name);

        // then
        assertThat(result).isEmpty();

        verify(playerRepository)
                .findAllByAnyDisplayName(name);

        verify(playerRepository)
                .findAllByAliasKey(normalizedName);

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("단일 단어로 구성된 이름은 축약하지 않는다")
    void findCandidatesWithSingleWordName() {
        // given
        when(playerRepository.findAllByAnyDisplayName("Neymar"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("neymar"))
                .thenReturn(List.of());

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Neymar");

        // then
        assertThat(result).isEmpty();

        verify(playerRepository)
                .findAllByAnyDisplayName("Neymar");

        verify(playerRepository)
                .findAllByAliasKey("neymar");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("악센트가 포함된 라틴 문자 이름도 축약할 수 있다")
    void findAbbreviatedNameWithAccent() {
        // given
        Player player =
                Player.createPlayer("K. Mbappé", 100L);

        when(playerRepository.findAllByAnyDisplayName("Kylian Mbappé"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("kylianmbappe"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAnyDisplayName("K. Mbappé"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Kylian Mbappé");

        // then
        assertThat(result).containsExactly(player);

        verify(playerRepository)
                .findAllByAnyDisplayName("Kylian Mbappé");

        verify(playerRepository)
                .findAllByAliasKey("kylianmbappe");

        verify(playerRepository)
                .findAllByAnyDisplayName("K. Mbappé");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("하이픈이 포함된 두 단어 이름도 축약할 수 있다")
    void findAbbreviatedNameWithHyphen() {
        // given
        Player player =
                Player.createPlayer("S. Heung-min", 100L);

        when(playerRepository.findAllByAnyDisplayName("Son Heung-min"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("sonheungmin"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAnyDisplayName("S. Heung-min"))
                .thenReturn(List.of(player));

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Son Heung-min");

        // then
        assertThat(result).containsExactly(player);

        verify(playerRepository)
                .findAllByAnyDisplayName("Son Heung-min");

        verify(playerRepository)
                .findAllByAliasKey("sonheungmin");

        verify(playerRepository)
                .findAllByAnyDisplayName("S. Heung-min");

        verifyNoMoreInteractions(playerRepository);
    }


    @Test
    @DisplayName("모든 이름 검색에 실패하면 빈 목록을 반환한다")
    void findCandidatesWithoutMatch() {
        // given
        when(playerRepository.findAllByAnyDisplayName("Unknown Player"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("unknownplayer"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAnyDisplayName("U. Player"))
                .thenReturn(List.of());

        when(playerRepository.findAllByAliasKey("uplayer"))
                .thenReturn(List.of());

        // when
        List<Player> result =
                playerNameResolver.findCandidates("Unknown Player");

        // then
        assertThat(result).isEmpty();

        var inOrder = inOrder(playerRepository);

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("Unknown Player");

        inOrder.verify(playerRepository)
                .findAllByAliasKey("unknownplayer");

        inOrder.verify(playerRepository)
                .findAllByAnyDisplayName("U. Player");

        inOrder.verify(playerRepository)
                .findAllByAliasKey("uplayer");

        verifyNoMoreInteractions(playerRepository);
    }
}