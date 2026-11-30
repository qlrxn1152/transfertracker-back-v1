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
        var post = posts.findLockedById(postId).orElse(null);
        if (post == null || !Objects.equals(post.getContent(), article)) return false;
        if ("COMPLETED".equals(post.getContextAnalysisStatus())) return false;
        if (analysis == null || !Objects.equals(postId, analysis.postId()) || analysis.transferContexts() == null
                || analysis.transferContexts().size() > 8) {
            post.recordNewsAnalysis(null, "FAILED"); return false;
        }
        PostNewsType type;
        try { type = PostNewsType.valueOf(analysis.newsType()); }
        catch (RuntimeException ex) { post.recordNewsAnalysis(null, "FAILED"); return false; }
        boolean nonTransfer = Set.of(PostNewsType.GENERAL_NEWS, PostNewsType.MANAGER_CHANGE, PostNewsType.UNKNOWN).contains(type);
        if (nonTransfer) {
            if (!analysis.transferContexts().isEmpty()) { post.recordNewsAnalysis(null, "FAILED"); return false; }
            post.recordNewsAnalysis(type, type == PostNewsType.UNKNOWN ? "UNRESOLVED" : "COMPLETED");
            return true;
        }
        if (analysis.transferContexts().isEmpty()) { post.recordNewsAnalysis(type, "UNRESOLVED"); return false; }
        var rows = new ArrayList<PostTransferContext>();
        var seen = new HashSet<List<String>>();
        for (var c : analysis.transferContexts()) {
            if (c == null || !validName(c.playerName()) || c.evidence() == null
                    || c.evidence().isBlank() || !article.contains(c.evidence())) {
                post.recordNewsAnalysis(type, "FAILED"); return false;
            }
            String ko = validName(c.playerNameKo()) ? c.playerNameKo().strip() : null;
            // The quoted evidence must name the subject in at least one supplied spelling.
            String evidenceKey = EntityNameNormalizer.normalize(c.evidence());
            if (!mentioned(evidenceKey, c.playerName()) && !mentioned(evidenceKey, ko)) {
                post.recordNewsAnalysis(type, "FAILED"); return false;
            }
            String from = supportedName(c.fromTeamName(), evidenceKey);
            String to = supportedName(c.toTeamName(), evidenceKey);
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
            if (playerId == null && ko != null) playerId = PlayerNameResolver.resolve(players, ko, fromId, postId,
                    post.getContentCreatedAt().toLocalDate()).player().map(p -> p.getId()).orElse(null);
            var key = List.of(EntityNameNormalizer.normalize(c.playerName()), from == null ? "" : EntityNameNormalizer.normalize(from),
                    to == null ? "" : EntityNameNormalizer.normalize(to), stage == null ? "" : stage);
            if (!seen.add(key)) continue;
            rows.add(new PostTransferContext(postId, rows.size(), playerId, fromId, toId,
                    c.playerName().strip(), ko, from, to, stage, c.evidence()));
        }
        contexts.saveAll(rows);
        post.recordNewsAnalysis(type, "COMPLETED");
        return true;
    }
    private static boolean validName(String name) { return name != null && !name.isBlank() && name.length() <= 255; }
    private static boolean mentioned(String evidence, String name) {
        if (!validName(name)) return false;
        String key = EntityNameNormalizer.normalize(name);
        return !key.isBlank() && evidence.contains(key);
    }
    private static String supportedName(String name, String evidence) {
        return mentioned(evidence, name) ? name.strip() : null;
    }
    private Long teamId(String name) {
        if (name == null) return null;
        var matches = TeamNameResolver.candidates(teams, name);
        return matches.size() == 1 ? matches.getFirst().getId() : null;
    }
}
