package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.post.domain.*;
import com.dhoon.transfertracker.internal.post.record.PostNewsAnalysis;
import com.dhoon.transfertracker.internal.post.repository.*;
import com.dhoon.transfertracker.internal.player.repository.PlayerRepository;
import com.dhoon.transfertracker.internal.team.repository.TeamRepository;
import com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class PostNewsContextService {
    private final PostRepository posts;
    private final PostTransferContextRepository contexts;
    private final PlayerRepository players;
    private final TeamRepository teams;

    private static final Set<String> STAGES = Set.of("INTEREST", "NEGOTIATING", "BID_SUBMITTED",
            "AGREEMENT", "HERE_WE_GO", "OFFICIAL", "CONTRACT_EXTENSION");

    @Transactional
    public boolean store(Long postId, String article, PostNewsAnalysis analysis) {
        return store(postId, article, analysis, false);
    }

    @Transactional
    public boolean store(Long postId, String article, PostNewsAnalysis analysis, boolean refresh) {
        var post = posts.findLockedById(postId).orElse(null);
        if (post == null || !Objects.equals(post.getContent(), article)) return false;
        boolean previouslyCompleted = "COMPLETED".equals(post.getContextAnalysisStatus());
        if (previouslyCompleted && !refresh) return false;
        // Never replace a successful classification with an incompatible reclassification.
        if (previouslyCompleted && (analysis == null || post.getNewsType() == null
                || !post.getNewsType().name().equals(analysis.newsType()))) return false;
        if (analysis == null || !Objects.equals(postId, analysis.postId()) || analysis.transferContexts() == null
                || analysis.transferContexts().size() > 8) {
            if (!previouslyCompleted) post.recordNewsAnalysis(null, "FAILED"); return false;
        }
        PostNewsType type;
        try { type = PostNewsType.valueOf(analysis.newsType()); }
        catch (RuntimeException ex) { if (!previouslyCompleted) post.recordNewsAnalysis(null, "FAILED"); return false; }
        boolean nonTransfer = Set.of(PostNewsType.GENERAL_NEWS, PostNewsType.MANAGER_CHANGE, PostNewsType.UNKNOWN).contains(type);
        if (nonTransfer) {
            if (!analysis.transferContexts().isEmpty()) { if (!previouslyCompleted) post.recordNewsAnalysis(null, "FAILED"); return false; }
            if (previouslyCompleted) return false;
            post.recordNewsAnalysis(type, type == PostNewsType.UNKNOWN ? "UNRESOLVED" : "COMPLETED");
            return true;
        }
        if (analysis.transferContexts().isEmpty()) { if (!previouslyCompleted) post.recordNewsAnalysis(type, "UNRESOLVED"); return false; }
        var rows = new ArrayList<PostTransferContext>();
        var seen = new HashSet<List<String>>();
        for (var c : analysis.transferContexts()) {
            if (c == null || !validName(c.playerName()) || c.evidence() == null
                    || c.evidence().isBlank() || !article.contains(c.evidence())) {
                if (!previouslyCompleted) post.recordNewsAnalysis(type, "FAILED"); return false;
            }
            String ko = validName(c.playerNameKo()) ? c.playerNameKo().strip() : null;
            // The quoted evidence must name the subject in at least one supplied spelling.
            String evidenceKey = EntityNameNormalizer.normalize(c.evidence());
            String from = supportedTeamName(c.fromTeamName(), evidenceKey);
            String to = supportedTeamName(c.toTeamName(), evidenceKey);
            String stage = c.stage() != null && STAGES.contains(c.stage()) ? c.stage() : null;
            if ("CONTRACT_EXTENSION".equals(stage) || type == PostNewsType.CONTRACT_EXTENSION) {
                from = null; to = null;
            }
            Long fromId = teamId(from), toId = teamId(to);
            if ((fromId != null && fromId.equals(toId)) || (from != null && to != null
                    && EntityNameNormalizer.normalize(from).equals(EntityNameNormalizer.normalize(to)))) {
                from = null; to = null; fromId = null; toId = null;
            }
            var match = PlayerNameResolver.resolve(players, c.playerName().strip(), fromId, postId,
                    post.getContentCreatedAt().toLocalDate());
            Long playerId = match.player().map(p -> p.getId()).orElse(null);
            if (ko != null) {
                Long koreanId = PlayerNameResolver.resolve(players, ko, fromId, postId,
                        post.getContentCreatedAt().toLocalDate()).player().map(p -> p.getId()).orElse(null);
                if (playerId != null && koreanId != null && !playerId.equals(koreanId)) playerId = null;
                else if (playerId == null) playerId = koreanId;
            }
            boolean subjectInEvidence = mentioned(evidenceKey, c.playerName()) || mentioned(evidenceKey, ko);
            if (!subjectInEvidence && playerId != null) {
                subjectInEvidence = players.findReviewAliases(playerId, org.springframework.data.domain.PageRequest.of(0, 50))
                        .stream().anyMatch(alias -> mentioned(evidenceKey, alias));
            }
            if (!subjectInEvidence) {
                if (!previouslyCompleted) post.recordNewsAnalysis(type, "FAILED");
                return false;
            }
            var key = List.of(EntityNameNormalizer.normalize(c.playerName()), from == null ? "" : EntityNameNormalizer.normalize(from),
                    to == null ? "" : EntityNameNormalizer.normalize(to), stage == null ? "" : stage);
            if (!seen.add(key)) continue;
            rows.add(new PostTransferContext(postId, rows.size(), playerId, fromId, toId,
                    c.playerName().strip(), ko, from, to, stage, c.evidence()));
        }
        if (previouslyCompleted) {
            var existing = contexts.findAllByPostIdOrderByContextOrderAsc(postId);
            // Refresh is additive: fill gaps only for a uniquely compatible existing context.
            // Never append an alternative inferred from a different analysis of an already completed article.
            boolean changed = false;
            for (var old : existing) {
                var compatible = rows.stream().filter(n -> old.compatibleWith(n)).toList();
                if (compatible.size() == 1 && existing.stream().filter(e -> e.compatibleWith(compatible.getFirst())).count() == 1)
                    changed |= old.fillMissingFrom(compatible.getFirst());
            }
            linkContexts(postId, existing);
            if (changed) existing.forEach(this::resolveFailureRecords);
            return changed;
        }
        contexts.saveAll(rows);
        linkContexts(postId, rows);
        rows.forEach(this::resolveFailureRecords);
        post.recordNewsAnalysis(type, "COMPLETED");
        return true;
    }
    private void linkContexts(Long postId, List<PostTransferContext> rows) {
        var playerIds = new TreeSet<Long>();
        var teamIds = new TreeSet<Long>();
        for (var row : rows) {
            if (row.getPlayerId() != null) playerIds.add(row.getPlayerId());
            if (row.getFromTeamId() != null) teamIds.add(row.getFromTeamId());
            if (row.getToTeamId() != null) teamIds.add(row.getToTeamId());
        }
        playerIds.forEach(id -> posts.linkContextPlayer(postId, id));
        teamIds.forEach(id -> posts.linkContextTeam(postId, id));
    }

    @Transactional
    public boolean reconcileLinks(Long postId) {
        var post = posts.findLockedById(postId).orElse(null);
        if (post == null || !"COMPLETED".equals(post.getContextAnalysisStatus())) return false;
        var rows = contexts.findAllByPostIdOrderByContextOrderAsc(postId);
        if (rows.isEmpty()) return false;
        linkContexts(postId, rows);
        return true;
    }

    public record MissingPlayer(Long contextId, Long postId, String name, Long originId,
            Long originApiId, java.time.LocalDate asOf, String evidence) {}

    @Transactional(readOnly = true)
    public List<MissingPlayer> missingPlayers(Long postId) {
        var post = posts.findById(postId).orElse(null);
        if (post == null || !"COMPLETED".equals(post.getContextAnalysisStatus())) return List.of();
        var result = new ArrayList<MissingPlayer>();
        for (var row : contexts.findAllByPostIdOrderByContextOrderAsc(postId)) {
            if (row.getPlayerId() != null || row.getFromTeamId() == null
                    || !mentioned(EntityNameNormalizer.normalize(row.getEvidence()), row.getPlayerName())) continue;
            var team = teams.findById(row.getFromTeamId()).orElse(null);
            if (team != null) result.add(new MissingPlayer(row.getId(), postId, row.getPlayerName(),
                    team.getId(), team.getApiFootballId(), post.getContentCreatedAt().toLocalDate(), row.getEvidence()));
        }
        return result;
    }

    @Transactional
    public boolean attachVerifiedPlayer(MissingPlayer target,
            com.dhoon.transfertracker.internal.player.sync.dto.PlayerSyncData data) {
        var post = posts.findLockedById(target.postId()).orElse(null);
        if (post == null || !"COMPLETED".equals(post.getContextAnalysisStatus())
                || !post.getContentCreatedAt().toLocalDate().equals(target.asOf())) return false;
        var row = contexts.findById(target.contextId()).orElse(null);
        if (row == null || !Objects.equals(row.getPostId(), target.postId())
                || row.getPlayerId() != null || !Objects.equals(row.getFromTeamId(), target.originId())
                || !Objects.equals(row.getPlayerName(), target.name())
                || !Objects.equals(row.getEvidence(), target.evidence())) return false;
        var origin = teams.findById(target.originId()).orElse(null);
        if (origin == null || !Objects.equals(origin.getApiFootballId(), target.originApiId())) return false;
        var aliases = com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator.names(data.playerName(), data.fullName(),
                com.dhoon.transfertracker.internal.mapping.EntityAliasGenerator.shortDisplayName(data.playerName(), data.fullName()));
        if (!aliases.containsKey(EntityNameNormalizer.normalize(target.name()))) return false;
        var player = players.findByApiFootballId(data.apiFootballId()).orElseGet(() ->
                players.saveAndFlush(com.dhoon.transfertracker.internal.player.domain.Player.createPlayer(data.playerName(), data.apiFootballId())));
        players.registerAliases(player, player.getPlayerName(), player.getPlayerNameKo(),
                data.playerName(), data.fullName(), aliases.get(EntityNameNormalizer.normalize(target.name())));
        var enriched = new PostTransferContext(row.getPostId(), row.getContextOrder(), player.getId(),
                row.getFromTeamId(), row.getToTeamId(), row.getPlayerName(), row.getPlayerNameKo(),
                row.getFromTeamName(), row.getToTeamName(), row.getStage(), row.getEvidence());
        if (!row.fillMissingFrom(enriched)) return false;
        linkContexts(target.postId(), List.of(row));
        resolveFailureRecords(row);
        return true;
    }

    private void resolveFailureRecords(PostTransferContext row) {
        if (row.getPlayerId() != null) {
            markResolved(row.getPostId(), "PLAYER", row.getPlayerName());
            markResolved(row.getPostId(), "PLAYER", row.getPlayerNameKo());
        }
        if (row.getFromTeamId() != null) markResolved(row.getPostId(), "TEAM", row.getFromTeamName());
        if (row.getToTeamId() != null) markResolved(row.getPostId(), "TEAM", row.getToTeamName());
    }

    private void markResolved(Long postId, String type, String name) {
        if (validName(name)) posts.markMappingResolved(postId, type, EntityNameNormalizer.normalize(name));
    }

    private static boolean validName(String name) { return name != null && !name.isBlank() && name.length() <= 255; }
    private static boolean mentioned(String evidence, String name) {
        if (!validName(name)) return false;
        String key = EntityNameNormalizer.normalize(name);
        return !key.isBlank() && evidence.contains(key);
    }
    private String supportedTeamName(String name, String evidence) {
        if (!validName(name)) return null;
        if (mentioned(evidence, name)) return name.strip();
        var matches = TeamNameResolver.candidates(teams, name);
        if (matches.size() != 1) return null;
        var team = matches.getFirst();
        if (mentioned(evidence, team.getTeamName()) || mentioned(evidence, team.getTeamNameKo())
                || teams.findReviewAliases(team.getId(), org.springframework.data.domain.PageRequest.of(0, 50))
                    .stream().anyMatch(alias -> mentioned(evidence, alias))) return name.strip();
        return null;
    }
    private Long teamId(String name) {
        if (name == null) return null;
        var matches = TeamNameResolver.candidates(teams, name);
        return matches.size() == 1 ? matches.getFirst().getId() : null;
    }
}
