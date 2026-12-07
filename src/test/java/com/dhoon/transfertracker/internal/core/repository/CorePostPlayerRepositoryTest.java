package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.domain.CorePostPlayer;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Testcontainers
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class CorePostPlayerRepositoryTest {

    @Container
    static MySQLContainer mysql =
            new MySQLContainer("mysql:8.4");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    private CorePostPlayerRepository corePostPlayerRepository;

    @Autowired
    private CorePostRepository corePostRepository;

    @Autowired
    private EntityManager em;


    @Test
    @DisplayName("게시물과 선수를 정상적으로 연결하여 저장한다")
    void saveCorePostPlayer() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        CorePostPlayer corePostPlayer =
                CorePostPlayer.create(post, player);

        // when
        CorePostPlayer saved =
                corePostPlayerRepository.save(corePostPlayer);

        em.flush();
        em.clear();

        // then
        assertThat(saved.getId()).isNotNull();

        assertThat(corePostPlayerRepository.findById(saved.getId()))
                .isPresent();
    }


    @Test
    @DisplayName("하나의 게시물에 여러 선수를 연결할 수 있다")
    void saveMultiplePlayersForOnePost() {
        // given
        CorePost post = savePost("100");

        Player player1 = savePlayer("Saka", 10L);
        Player player2 = savePlayer("Rice", 20L);
        Player player3 = savePlayer("Odegaard", 30L);

        // when
        corePostPlayerRepository.saveAll(List.of(
                CorePostPlayer.create(post, player1),
                CorePostPlayer.create(post, player2),
                CorePostPlayer.create(post, player3)
        ));

        em.flush();
        em.clear();

        // then
        List<CorePostPlayer> results =
                corePostPlayerRepository.findAll();

        assertThat(results)
                .hasSize(3)
                .allSatisfy(result ->
                        assertThat(result.getCorePost().getId())
                                .isEqualTo(post.getId())
                );

        assertThat(results)
                .extracting(result -> result.getPlayer().getId())
                .containsExactlyInAnyOrder(
                        player1.getId(),
                        player2.getId(),
                        player3.getId()
                );
    }


    @Test
    @DisplayName("여러 게시물에 동일한 선수를 연결할 수 있다")
    void saveSamePlayerForMultiplePosts() {
        // given
        CorePost post1 = savePost("100");
        CorePost post2 = savePost("200");
        CorePost post3 = savePost("300");

        Player player = savePlayer("Saka", 10L);

        // when
        corePostPlayerRepository.saveAll(List.of(
                CorePostPlayer.create(post1, player),
                CorePostPlayer.create(post2, player),
                CorePostPlayer.create(post3, player)
        ));

        em.flush();
        em.clear();

        // then
        List<CorePostPlayer> results =
                corePostPlayerRepository.findAll();

        assertThat(results)
                .hasSize(3)
                .allSatisfy(result ->
                        assertThat(result.getPlayer().getId())
                                .isEqualTo(player.getId())
                );

        assertThat(results)
                .extracting(result -> result.getCorePost().getId())
                .containsExactlyInAnyOrder(
                        post1.getId(),
                        post2.getId(),
                        post3.getId()
                );
    }


    @Test
    @DisplayName("동일한 게시물과 선수를 중복 연결할 수 없다")
    void saveDuplicateCorePostPlayer() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        corePostPlayerRepository.saveAndFlush(
                CorePostPlayer.create(post, player)
        );

        em.clear();

        CorePost foundPost =
                em.getReference(CorePost.class, post.getId());

        Player foundPlayer =
                em.getReference(Player.class, player.getId());

        CorePostPlayer duplicate =
                CorePostPlayer.create(foundPost, foundPlayer);

        // when & then
        assertThatThrownBy(() ->
                corePostPlayerRepository.saveAndFlush(duplicate)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }


    @Test
    @DisplayName("저장된 게시물과 선수의 연관관계를 정상적으로 조회한다")
    void findCorePostPlayer() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        CorePostPlayer saved = corePostPlayerRepository.saveAndFlush(
                CorePostPlayer.create(post, player)
        );

        em.clear();

        // when
        CorePostPlayer result = corePostPlayerRepository
                .findById(saved.getId())
                .orElseThrow();

        // then
        assertThat(result.getCorePost().getId())
                .isEqualTo(post.getId());

        assertThat(result.getCorePost().getExternalPostId())
                .isEqualTo("100");

        assertThat(result.getPlayer().getId())
                .isEqualTo(player.getId());

        assertThat(result.getPlayer().getPlayerName())
                .isEqualTo("Saka");
    }


    @Test
    @DisplayName("게시물과 선수의 연결 데이터를 삭제할 수 있다")
    void deleteCorePostPlayer() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        CorePostPlayer saved = corePostPlayerRepository.saveAndFlush(
                CorePostPlayer.create(post, player)
        );

        em.clear();

        // when
        corePostPlayerRepository.deleteById(saved.getId());

        em.flush();
        em.clear();

        // then
        assertThat(corePostPlayerRepository.findById(saved.getId()))
                .isEmpty();
    }


    @Test
    @DisplayName("연결 데이터를 삭제해도 게시물과 선수는 삭제되지 않는다")
    void preserveParentEntitiesAfterDelete() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        CorePostPlayer saved = corePostPlayerRepository.saveAndFlush(
                CorePostPlayer.create(post, player)
        );

        em.clear();

        // when
        corePostPlayerRepository.deleteById(saved.getId());

        em.flush();
        em.clear();

        // then
        assertThat(corePostPlayerRepository.findById(saved.getId()))
                .isEmpty();

        assertThat(em.find(CorePost.class, post.getId()))
                .isNotNull();

        assertThat(em.find(Player.class, player.getId()))
                .isNotNull();
    }


    @Test
    @DisplayName("선수와 연결된 게시물은 바로 삭제할 수 없다")
    void deleteReferencedCorePost() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        corePostPlayerRepository.saveAndFlush(
                CorePostPlayer.create(post, player)
        );

        em.clear();

        // when & then
        assertThatThrownBy(() -> {
            corePostRepository.deleteById(post.getId());
            corePostRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }


    @Test
    @DisplayName("게시물과 연결된 선수는 바로 삭제할 수 없다")
    void deleteReferencedPlayer() {
        // given
        CorePost post = savePost("100");
        Player player = savePlayer("Saka", 10L);

        corePostPlayerRepository.saveAndFlush(
                CorePostPlayer.create(post, player)
        );

        em.clear();

        // when & then
        assertThatThrownBy(() -> {
            Player foundPlayer =
                    em.find(Player.class, player.getId());

            em.remove(foundPlayer);
            em.flush();
        }).isInstanceOf(
                jakarta.persistence.PersistenceException.class
        );
    }


    // ============================================
    // Test Fixture
    // ============================================

    private CorePost savePost(String externalPostId) {
        return corePostRepository.save(
                CorePost.createPost(
                        PostJournalist.FABRIZIO_ROMANO,
                        "content-" + externalPostId,
                        externalPostId,
                        Instant.parse("2025-01-01T10:00:00Z"),
                        true
                )
        );
    }

    private Player savePlayer(String playerName, Long apiFootballId) {
        Player player = Player.createPlayer(
                playerName,
                apiFootballId
        );

        em.persist(player);

        return player;
    }
}