package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.external.openai.client.OpenAiClient;
import com.dhoon.transfertracker.internal.mapping.EntityNameNormalizer;
import com.dhoon.transfertracker.internal.post.record.TeamAssignPostResult;
import com.dhoon.transfertracker.internal.post.record.TransferCandidateReview;
import java.util.List;
import java.util.Objects;

@lombok.extern.slf4j.Slf4j
final class TransferCandidateReviewService {
    private TransferCandidateReviewService() {}

    static TeamAssignPostResult review(PostSaveTxService tx, OpenAiClient ai, String article, TeamAssignPostResult result) {
        if (result == null || result.transferContext() == null || result.playerNames() == null || result.teamNames() == null) return result;
        result = reviewTeam(tx, ai, article, result, true);
        result = reviewTeam(tx, ai, article, result, false);
        var context = result.transferContext();
        if (context.playerName() == null || !result.playerNames().contains(context.playerName())) return result;
        try {
            var request = tx.preparePlayerReview(result, article);
            if (request == null || request.candidates().isEmpty()) return result;
            var decision = ai.reviewTransferCandidate(request);
            if (!validDecision(request, decision)) return result;
            // Re-resolve the chosen canonical name against the live catalog before passing it
            // to the existing assignment path. No model-selected IDs are persisted directly.
            if (!tx.verifyPlayerReview(result, decision)) return result;
            String name = decision.canonicalName();
            var names = result.playerNames().stream().map(n -> Objects.equals(n, context.playerName()) ? name : n).distinct().toList();
            return new TeamAssignPostResult(result.postId(), result.teamNames(), names,
                    new TeamAssignPostResult.TransferContext(name, context.fromTeamName(), context.toTeamName(), context.stage()));
        } catch (RuntimeException e) {
            log.warn("transfer_candidate_review_failed postId={} error={}", result.postId(), e.getClass().getSimpleName());
            return result;
        }
    }

    private static TeamAssignPostResult reviewTeam(PostSaveTxService tx, OpenAiClient ai, String article,
                                                   TeamAssignPostResult result, boolean origin) {
        var context = result.transferContext();
        String originalName = origin ? context.fromTeamName() : context.toTeamName();
        if (originalName == null || !result.teamNames().contains(originalName)) return result;
        try {
            var request = tx.prepareTeamReview(result, article, originalName);
            if (request == null || request.candidates().isEmpty()) return result;
            var decision = ai.reviewTransferCandidate(request);
            if (!validDecision(request, decision) || !tx.verifyTeamReview(result, originalName, decision)) return result;
            String name = decision.canonicalName();
            String from = origin ? name : context.fromTeamName();
            String to = origin ? context.toTeamName() : name;
            if (from != null && to != null && EntityNameNormalizer.normalize(from).equals(EntityNameNormalizer.normalize(to))) return result;
            var names = result.teamNames().stream().map(n -> Objects.equals(n, originalName) ? name : n).distinct().toList();
            return new TeamAssignPostResult(result.postId(), names, result.playerNames(),
                    new TeamAssignPostResult.TransferContext(context.playerName(), from, to, context.stage()));
        } catch (RuntimeException e) {
            log.warn("transfer_team_review_failed postId={} error={}", result.postId(), e.getClass().getSimpleName());
            return result;
        }
    }

    static boolean validDecision(TransferCandidateReview.Request request, TransferCandidateReview.Decision decision) {
        if (decision == null || decision.selectedId() == null || decision.canonicalName() == null
                || decision.articleEvidence() == null || decision.articleEvidence().isBlank()
                || !request.article().contains(decision.articleEvidence())) return false;
        var candidate = request.candidates().stream().filter(c -> Objects.equals(c.id(), decision.selectedId())).findFirst();
        if (candidate.isEmpty()) return false;
        var c = candidate.get();
        if (!Objects.equals(c.name(), decision.canonicalName()) && !c.aliases().contains(decision.canonicalName())) return false;
        String evidence = EntityNameNormalizer.normalize(decision.articleEvidence());
        if (evidence.length() < 3) return false;
        // The article may mention multiple players/clubs. Evidence must also relate
        // to the originally extracted subject, not merely another named entity.
        String extracted = EntityNameNormalizer.normalize(request.extractedName());
        boolean extractedMatchesCandidate = java.util.stream.Stream.concat(
                java.util.stream.Stream.of(c.name()), c.aliases().stream())
                .anyMatch(n -> extracted.equals(EntityNameNormalizer.normalize(n)));
        if (!evidence.equals(extracted) && !extractedMatchesCandidate
                && !closeSpelling(extracted, evidence)) return false;
        // A literal name match is strong evidence; otherwise require club evidence plus
        // the same extracted name in the article. The latter never bypasses the resolver.
        var literalMatches = request.candidates().stream().filter(candidateEntry ->
                java.util.stream.Stream.concat(java.util.stream.Stream.of(candidateEntry.name()), candidateEntry.aliases().stream())
                        .anyMatch(n -> evidence.equals(EntityNameNormalizer.normalize(n)))).toList();
        if (literalMatches.size() == 1 && Objects.equals(literalMatches.getFirst().id(), c.id())) return true;
        // Club evidence may disambiguate only when exactly one supplied candidate has it.
        return c.originEvidence()
                && request.candidates().stream().filter(TransferCandidateReview.Candidate::originEvidence).count() == 1
                && (literalMatches.stream().anyMatch(m -> Objects.equals(m.id(), c.id()))
                    || evidence.equals(EntityNameNormalizer.normalize(request.extractedName())));
    }
    private static boolean closeSpelling(String a, String b) {
        if (a.length() < 6 || b.length() < 6 || Math.abs(a.length() - b.length()) > 1) return false;
        int i = 0, j = 0, differences = 0;
        while (i < a.length() && j < b.length()) {
            if (a.charAt(i) == b.charAt(j)) { i++; j++; continue; }
            if (++differences > 1) return false;
            if (a.length() >= b.length()) i++;
            if (b.length() >= a.length()) j++;
        }
        return differences + a.length() - i + b.length() - j <= 1;
    }
}
