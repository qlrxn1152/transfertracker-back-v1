package com.dhoon.transfertracker.internal.core.repository;

import com.dhoon.transfertracker.config.QueryDslConfig;
import com.dhoon.transfertracker.internal.core.domain.CorePost;
import com.dhoon.transfertracker.internal.core.domain.CorePostTeam;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import com.dhoon.transfertracker.internal.team.domain.Team;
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
class CorePostTeamRepositoryTest {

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
    private CorePostTeamRepository corePostTeamRepository;

    @Autowired
    private CorePostRepository corePostRepository;

    @Autowired
    private EntityManager em;


    @Test
    @DisplayName("게시물과 팀을 정상적으로 연결하여 저장한다")
    void saveCorePostTeam() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        CorePostTeam corePostTeam =
                CorePostTeam.create(post, team);

        // when
        CorePostTeam saved = corePostTeamRepository.save(corePostTeam);

        em.flush();
        em.clear();

        // then
        assertThat(saved.getId()).isNotNull();

        assertThat(corePostTeamRepository.findById(saved.getId()))
                .isPresent();
    }


    @Test
    @DisplayName("하나의 게시물에 여러 팀을 연결할 수 있다")
    void saveMultipleTeamsForOnePost() {
        // given
        CorePost post = savePost("100");

        Team team1 = saveTeam("Arsenal", 10L);
        Team team2 = saveTeam("Chelsea", 20L);
        Team team3 = saveTeam("Liverpool", 30L);

        // when
        corePostTeamRepository.saveAll(List.of(
                CorePostTeam.create(post, team1),
                CorePostTeam.create(post, team2),
                CorePostTeam.create(post, team3)
        ));

        em.flush();
        em.clear();

        // then
        List<CorePostTeam> results =
                corePostTeamRepository.findAll();

        assertThat(results)
                .hasSize(3)
                .allSatisfy(result ->
                        assertThat(result.getCorePost().getId())
                                .isEqualTo(post.getId())
                );

        assertThat(results)
                .extracting(result -> result.getTeam().getId())
                .containsExactlyInAnyOrder(
                        team1.getId(),
                        team2.getId(),
                        team3.getId()
                );
    }


    @Test
    @DisplayName("여러 게시물에 동일한 팀을 연결할 수 있다")
    void saveSameTeamForMultiplePosts() {
        // given
        CorePost post1 = savePost("100");
        CorePost post2 = savePost("200");
        CorePost post3 = savePost("300");

        Team team = saveTeam("Arsenal", 10L);

        // when
        corePostTeamRepository.saveAll(List.of(
                CorePostTeam.create(post1, team),
                CorePostTeam.create(post2, team),
                CorePostTeam.create(post3, team)
        ));

        em.flush();
        em.clear();

        // then
        List<CorePostTeam> results =
                corePostTeamRepository.findAll();

        assertThat(results)
                .hasSize(3)
                .allSatisfy(result ->
                        assertThat(result.getTeam().getId())
                                .isEqualTo(team.getId())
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
    @DisplayName("동일한 게시물과 팀을 중복 연결할 수 없다")
    void saveDuplicateCorePostTeam() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        corePostTeamRepository.saveAndFlush(
                CorePostTeam.create(post, team)
        );

        em.clear();

        CorePost foundPost =
                em.getReference(CorePost.class, post.getId());

        Team foundTeam =
                em.getReference(Team.class, team.getId());

        CorePostTeam duplicate =
                CorePostTeam.create(foundPost, foundTeam);

        // when & then
        assertThatThrownBy(() ->
                corePostTeamRepository.saveAndFlush(duplicate)
        ).isInstanceOf(DataIntegrityViolationException.class);
    }


    @Test
    @DisplayName("저장된 게시물과 팀의 연관관계를 정상적으로 조회한다")
    void findCorePostTeam() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        CorePostTeam saved = corePostTeamRepository.saveAndFlush(
                CorePostTeam.create(post, team)
        );

        em.clear();

        // when
        CorePostTeam result = corePostTeamRepository
                .findById(saved.getId())
                .orElseThrow();

        // then
        assertThat(result.getCorePost().getId())
                .isEqualTo(post.getId());

        assertThat(result.getCorePost().getExternalPostId())
                .isEqualTo("100");

        assertThat(result.getTeam().getId())
                .isEqualTo(team.getId());

        assertThat(result.getTeam().getTeamName())
                .isEqualTo("Arsenal");
    }


    @Test
    @DisplayName("게시물과 팀의 연결 데이터를 삭제할 수 있다")
    void deleteCorePostTeam() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        CorePostTeam saved = corePostTeamRepository.saveAndFlush(
                CorePostTeam.create(post, team)
        );

        em.clear();

        // when
        corePostTeamRepository.deleteById(saved.getId());

        em.flush();
        em.clear();

        // then
        assertThat(corePostTeamRepository.findById(saved.getId()))
                .isEmpty();
    }


    @Test
    @DisplayName("연결 데이터를 삭제해도 게시물과 팀은 삭제되지 않는다")
    void preserveParentEntitiesAfterDelete() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        CorePostTeam saved = corePostTeamRepository.saveAndFlush(
                CorePostTeam.create(post, team)
        );

        em.clear();

        // when
        corePostTeamRepository.deleteById(saved.getId());

        em.flush();
        em.clear();

        // then
        assertThat(corePostTeamRepository.findById(saved.getId()))
                .isEmpty();

        assertThat(em.find(CorePost.class, post.getId()))
                .isNotNull();

        assertThat(em.find(Team.class, team.getId()))
                .isNotNull();
    }


    @Test
    @DisplayName("팀과 연결된 게시물은 바로 삭제할 수 없다")
    void deleteReferencedCorePost() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        corePostTeamRepository.saveAndFlush(
                CorePostTeam.create(post, team)
        );

        em.clear();

        // when & then
        assertThatThrownBy(() -> {
            corePostRepository.deleteById(post.getId());
            corePostRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }


    @Test
    @DisplayName("게시물과 연결된 팀은 바로 삭제할 수 없다")
    void deleteReferencedTeam() {
        // given
        CorePost post = savePost("100");
        Team team = saveTeam("Arsenal", 10L);

        corePostTeamRepository.saveAndFlush(
                CorePostTeam.create(post, team)
        );

        em.clear();

        // when & then
        assertThatThrownBy(() -> {
            Team foundTeam = em.find(Team.class, team.getId());

            em.remove(foundTeam);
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

    private Team saveTeam(String teamName, Long apiFootballId) {
        Team team = Team.createTeam(teamName, apiFootballId);

        em.persist(team);

        return team;
    }
}