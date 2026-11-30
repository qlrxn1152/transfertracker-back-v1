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
    public boolean compatibleWith(PostTransferContext other) {
        if (other == null || !java.util.Objects.equals(postId, other.postId)) return false;
        boolean samePlayer = playerId != null && playerId.equals(other.playerId)
                || sameName(playerName, other.playerName) || sameName(playerNameKo, other.playerNameKo);
        return samePlayer && compatible(playerId, playerName, other.playerId, other.playerName)
                && compatible(fromTeamId, fromTeamName, other.fromTeamId, other.fromTeamName)
                && compatible(toTeamId, toTeamName, other.toTeamId, other.toTeamName)
                && (stage == null || other.stage == null || stage.equals(other.stage))
                && java.util.Objects.equals(evidence, other.evidence);
    }

    public boolean fillMissingFrom(PostTransferContext other) {
        if (!compatibleWith(other)) return false;
        Long nextFrom = fromTeamId != null ? fromTeamId : other.fromTeamId;
        Long nextTo = toTeamId != null ? toTeamId : other.toTeamId;
        String nextFromName = fromTeamName != null ? fromTeamName : other.fromTeamName;
        String nextToName = toTeamName != null ? toTeamName : other.toTeamName;
        String nextStage = stage != null ? stage : other.stage;
        if ((nextFrom != null && nextFrom.equals(nextTo)) || sameName(nextFromName, nextToName)) return false;
        if ("CONTRACT_EXTENSION".equals(nextStage) && (nextFrom != null || nextTo != null
                || nextFromName != null || nextToName != null)) return false;
        boolean changed = false;
        if (playerId == null && other.playerId != null) { playerId = other.playerId; changed = true; }
        if (playerNameKo == null && other.playerNameKo != null) { playerNameKo = other.playerNameKo; changed = true; }
        if (fromTeamId == null && nextFrom != null) { fromTeamId = nextFrom; changed = true; }
        if (toTeamId == null && nextTo != null) { toTeamId = nextTo; changed = true; }
        if (fromTeamName == null && nextFromName != null) { fromTeamName = nextFromName; changed = true; }
        if (toTeamName == null && nextToName != null) { toTeamName = nextToName; changed = true; }
        if (stage == null && nextStage != null) { stage = nextStage; changed = true; }
        return changed;
    }

    private static boolean compatible(Long a, String an, Long b, String bn) {
        if (a != null && b != null) return a.equals(b);
        return an == null || bn == null || sameName(an, bn);
    }

    private static boolean sameName(String a, String b) {
        return a != null && b != null && !a.isBlank() && !b.isBlank()
                && com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(a)
                    .equals(com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer.normalize(b));
    }
}
