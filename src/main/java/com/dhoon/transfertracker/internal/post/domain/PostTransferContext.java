package com.dhoon.transfertracker.internal.post.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "post_transfer_context")
public class PostTransferContext {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "context_id") private Long id;
    @Column(name = "post_id", nullable = false) private Long postId;
    @Column(name = "context_order", nullable = false) private int contextOrder;
    @Column(name = "player_id") private Long playerId;
    @Column(name = "from_team_id") private Long fromTeamId;
    @Column(name = "to_team_id") private Long toTeamId;
    @Column(name = "player_name", nullable = false) private String playerName;
    @Column(name = "player_name_ko") private String playerNameKo;
    @Column(name = "from_team_name") private String fromTeamName;
    @Column(name = "to_team_name") private String toTeamName;
    @Column(name = "transfer_stage", length = 32) private String stage;
    @Column(name = "evidence", nullable = false, columnDefinition = "TEXT") private String evidence;
    public PostTransferContext(Long postId, int order, Long playerId, Long fromId, Long toId,
            String playerName, String playerNameKo, String fromName, String toName, String stage, String evidence) {
        this.postId = postId; this.contextOrder = order; this.playerId = playerId;
        this.fromTeamId = fromId; this.toTeamId = toId; this.playerName = playerName;
        this.playerNameKo = playerNameKo; this.fromTeamName = fromName; this.toTeamName = toName;
        this.stage = stage; this.evidence = evidence;
    }
}
