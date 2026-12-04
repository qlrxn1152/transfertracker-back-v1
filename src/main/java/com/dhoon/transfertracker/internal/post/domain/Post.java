package com.dhoon.transfertracker.internal.post.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "post",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_post_external_post_id", columnNames = "external_post_id")
        },
        indexes = {
                @Index(name = "idx_post_related", columnList = "is_transfer_related"),
                @Index(name = "idx_post_content_created_at", columnList = "content_created_at")
        }
)
public class Post {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "journalist_name", nullable = false)
    private PostJournalist journalist;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "external_post_id", nullable = false, unique = true)
    private String externalPostId;

    @Column(name = "content_created_at", nullable = false)
    private LocalDateTime contentCreatedAt;

    @Column(name = "is_transfer_related", nullable = false)
    private boolean transferRelated;



    // =============================================== //

    @Enumerated(EnumType.STRING)
    @Column(name = "news_type", length = 32)
    private PostNewsType newsType;

    @Column(name = "context_analysis_status", length = 24)
    private String contextAnalysisStatus;

    public void recordNewsAnalysis(PostNewsType type, String status) {
        this.newsType = type;
        this.contextAnalysisStatus = status;
    }




    @Column(name = "transfer_player_id")
    private Long transferPlayerId;

    @Column(name = "transfer_from_team_id")
    private Long transferFromTeamId;

    @Column(name = "transfer_to_team_id")
    private Long transferToTeamId;

    @Column(name = "transfer_stage", length = 32)
    private String transferStage;

    @Column(name = "transfer_player_name", length = 255)
    private String transferPlayerName;

    @Column(name = "transfer_from_team_name", length = 255)
    private String transferFromTeamName;

    @Column(name = "transfer_to_team_name", length = 255)
    private String transferToTeamName;

    public void assignTransferPreview(Long playerId, Long fromTeamId, Long toTeamId, String stage) {
        assignTransferPreview(playerId, fromTeamId, toTeamId, stage, null, null, null);
    }

    public void assignTransferPreview(Long playerId, Long fromTeamId, Long toTeamId, String stage,
                                      String playerName, String fromName, String toName) {
        if (!transferRelated) return;
        this.transferPlayerId = playerId;
        this.transferFromTeamId = fromTeamId;
        this.transferToTeamId = java.util.Objects.equals(fromTeamId, toTeamId) ? null : toTeamId;
        this.transferStage = stage;
        this.transferPlayerName = playerName;
        this.transferFromTeamName = fromName;
        this.transferToTeamName = toName;
    }

    public static Post createPost(PostJournalist journalist, String content, String externalPostId, boolean transferRelated) {
        return new Post(journalist, content, externalPostId, transferRelated);
    }

    public void translate(String content) {
        this.content = content;
    }





    private Post(
            PostJournalist journalist,
            String content,
            String externalPostId,
            boolean transferRelated
    ) {
        this.journalist = journalist;
        this.content = content;
        this.externalPostId = externalPostId;
        this.transferRelated = transferRelated;
        this.contentCreatedAt = LocalDateTime.now();
    }

}
