package com.dhoon.transfertracker.internal.post.service;

import com.dhoon.transfertracker.TransferTrackerApplication;
import com.dhoon.transfertracker.internal.player.domain.Player;
import com.dhoon.transfertracker.internal.post.domain.*;
import com.dhoon.transfertracker.internal.post.dto.response.PostTransferPreview;
import com.dhoon.transfertracker.internal.post.query.service.PostQueryService;
import com.dhoon.transfertracker.internal.post.query.service.PostQueryTxService;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.repository.PostRepository;
import org.springframework.data.domain.PageRequest;
import com.dhoon.transfertracker.internal.post.sync.service.PostSaveTxService;
import com.dhoon.transfertracker.internal.team.domain.Team;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;
import java.time.LocalDateTime;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Testcontainers
@ActiveProfiles("test")
@ContextConfiguration(classes = TransferTrackerApplication.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostQueryService.class, PostQueryTxService.class, PostSaveTxService.class})
class PostTransferPreviewIntegrationTest {
    @Container static MySQLContainer mysql = new MySQLContainer("mysql:8.4");
    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", mysql::getJdbcUrl);
        r.add("spring.datasource.username", mysql::getUsername);
        r.add("spring.datasource.password", mysql::getPassword);
    }
    @Autowired EntityManager em;
    @Autowired PostQueryService queryService;
    @Autowired PostSaveTxService saveService;
    @Autowired PostRepository postRepository;

    @Test
    void pageUsesTwoBatchedMappingQueriesAndNeverInfersLegacyDirection() {
        Player player = Player.of("Preview Player", 990001L);
        Team from = Team.createTeam("Origin FC", 990002L);
        Team to = Team.createTeam("Destination FC", 990003L);
        em.persist(player); em.persist(from); em.persist(to);
        Post directed = post("directed", true);
        Post legacy = post("legacy", true);
        Post general = post("general", false);
        for (Post p : List.of(directed, legacy, general)) {
            em.persist(PostPlayer.postAssignPlayer(player, p));
            em.persist(PostTeam.postAssignTeam(from, p));
            em.persist(PostTeam.postAssignTeam(to, p));
        }
        directed.assignTransferPreview(player.getId(), from.getId(), to.getId(), "NEGOTIATING");
        em.flush(); em.clear();
        var statistics = em.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        var response = queryService.getPosts(0);
        assertThat(response.getTotalPostCount()).isEqualTo(3);
        var items = response.getPosts();
        var preview = items.stream().filter(p -> p.getPostId().equals(directed.getId())).findFirst().orElseThrow().getTransferPreview();
        assertThat(preview.stage()).isEqualTo("NEGOTIATING");
        assertThat(preview.player().photoUrl()).endsWith("/990001.png");
        assertThat(preview.fromTeam().teamId()).isEqualTo(from.getId());
        assertThat(preview.toTeam().teamId()).isEqualTo(to.getId());
        assertThat(preview.toTeam().logoUrl()).endsWith("/990003.png");
        var old = items.stream().filter(p -> p.getPostId().equals(legacy.getId())).findFirst().orElseThrow().getTransferPreview();
        assertThat(old.relatedTeams()).hasSize(2);
        assertThat(old.player().playerId()).isEqualTo(player.getId());
        assertThat(old.stage()).isNull();
        assertThat(old.fromTeam()).isNull();
        assertThat(old.toTeam()).isNull();
        assertThat(items.stream().filter(p -> p.getPostId().equals(general.getId())).findFirst().orElseThrow().getTransferPreview()).isNull();
        // First partial page can skip count; allow a count query if the implementation changes.
        assertThat(statistics.getPrepareStatementCount()).isBetween(3L, 4L);
    }

    @Test
    void assignmentStoresOnlyResolvedRolesAndPreservesPipelineStep() {
        Player player = Player.of("Preview Player", 990001L);
        Team from = Team.createTeam("Origin FC", 990002L);
        Team to = Team.createTeam("Destination FC", 990003L);
        em.persist(player); em.persist(from); em.persist(to);
        Post p = post("assignment", true);
        em.persist(PostSyncStatus.createPostSyncStatus(p));
        em.flush();
        var now = LocalDateTime.now();
        var claim = saveService.claimStep(p.getId(), PostSyncStep.ASSIGN, PostSaveTxService.ClaimMode.NEW,
                now.minusMinutes(5), now.minusMinutes(30), 3).orElseThrow();
        saveService.completeAssignment(claim, new TeamAssignPostResult(p.getId(),
                List.of("Origin FC", "Destination FC"), List.of("Preview Player"),
                new TeamAssignPostResult.TransferContext("Preview Player", "Origin FC", "Destination FC", "INTEREST")));
        em.flush(); em.clear();
        Post stored = em.find(Post.class, p.getId());
        assertThat(stored.getTransferPlayerId()).isEqualTo(player.getId());
        assertThat(stored.getTransferFromTeamId()).isEqualTo(from.getId());
        assertThat(stored.getTransferToTeamId()).isEqualTo(to.getId());
        assertThat(stored.getTransferStage()).isEqualTo("INTEREST");
        assertThat(queryService.getPost(p.getId()).getTransferPreview().stage()).isEqualTo("INTEREST");
    }

    @Test
    void unassignedRoleAndUnknownStageAreNotInvented() {
        Player player = Player.of("Preview Player", 990001L);
        Team team = Team.createTeam("Origin FC", 990002L);
        em.persist(player); em.persist(team);
        Post p = post("invalid-role", true);
        em.persist(PostSyncStatus.createPostSyncStatus(p));
        em.flush();
        var now = LocalDateTime.now();
        var claim = saveService.claimStep(p.getId(), PostSyncStep.ASSIGN, PostSaveTxService.ClaimMode.NEW,
                now.minusMinutes(5), now.minusMinutes(30), 3).orElseThrow();
        saveService.completeAssignment(claim, new TeamAssignPostResult(p.getId(), List.of("Origin FC"),
                List.of("Preview Player"), new TeamAssignPostResult.TransferContext("Preview Player",
                "Origin FC", "Unassigned FC", "UNKNOWN")));
        em.flush(); em.clear();
        PostTransferPreview preview = queryService.getPost(p.getId()).getTransferPreview();
        assertThat(preview.player()).isNotNull();
        assertThat(preview.fromTeam()).isNotNull();
        assertThat(preview.toTeam()).isNull();
        assertThat(preview.stage()).isNull();
    }

    @Test
    void historicalEnrichmentAddsMissingMappingsAndNeverReopensProcessing() {
        Player player = Player.of("Preview Player", 990001L);
        Team from = Team.createTeam("Origin FC", 990002L);
        Team to = Team.createTeam("Destination FC", 990003L);
        em.persist(player); em.persist(from); em.persist(to);
        Post legacy = post("historical", true);
        Post active = post("active", true);
        em.persist(PostSyncStatus.createPostSyncStatus(active));
        em.persist(PostTeam.postAssignTeam(from, legacy));
        em.persist(PostPlayer.postAssignPlayer(player, active));
        em.persist(PostTeam.postAssignTeam(from, active));
        em.flush(); em.clear();

        assertThat(postRepository.findTransferPreviewBackfillTargets(0L,
                PostSyncStatusType.COMPLETED, PageRequest.of(0, 25)))
                .extracting(Post::getId).containsExactly(legacy.getId());

        var context = new TeamAssignPostResult.TransferContext("Preview Player", "Origin FC", "Destination FC", "NEGOTIATING");
        var result = new TeamAssignPostResult(legacy.getId(), List.of("Origin FC", "Destination FC"), List.of("Preview Player"), context);
        assertThat(saveService.assignTransferPreviewForBackfill(result)).isTrue();
        assertThat(saveService.assignTransferPreviewForBackfill(result)).isFalse();
        assertThat(saveService.assignTransferPreviewForBackfill(new TeamAssignPostResult(active.getId(),
                result.teamNames(), result.playerNames(), context))).isFalse();
        em.flush(); em.clear();

        var preview = queryService.getPost(legacy.getId()).getTransferPreview();
        assertThat(preview.fromTeam()).isNotNull();
        assertThat(preview.toTeam().teamId()).isEqualTo(to.getId());
        assertThat(preview.player().playerId()).isEqualTo(player.getId());
        assertThat(preview.relatedTeams()).hasSize(2);
        assertThat(em.find(Post.class, active.getId()).getTransferPlayerId()).isNull();
    }

    private Post post(String id, boolean transfer) {
        Post p = Post.createPost(PostJournalist.FABRIZIO_ROMANO, "Football transfer news about Preview Player", id, transfer);
        em.persist(p);
        return p;
    }
}
