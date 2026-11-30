package com.dhoon.transfertracker.internal.post.sync.service;

import com.dhoon.transfertracker.internal.post.record.TransferCandidateReview.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

class TransferCandidateReviewServiceTest {
    private final Candidate first = new Candidate(1L, "M. Fofana",
            List.of("Malick Fofana"), false);
    private final Candidate second = new Candidate(2L, "M. Fofana",
            List.of("Mamadou Fofana"), false);
    private Request request(String article, Candidate... candidates) {
        return new Request(10L, article, "PLAYER", "Malick Fofana", List.of(candidates));
    }

    @Test
    void acceptsUniqueLiteralNameEvidence() {
        assertThat(TransferCandidateReviewService.validDecision(
                request("Malick Fofana is a target.", first, second),
                new Decision(1L, "Malick Fofana", "Malick Fofana"))).isTrue();
    }

    @Test
    void rejectsUnknownIdOrInventedAliasOrQuote() {
        var request = request("Malick Fofana is a target.", first, second);
        assertThat(TransferCandidateReviewService.validDecision(request,
                new Decision(99L, "Malick Fofana", "Malick Fofana"))).isFalse();
        assertThat(TransferCandidateReviewService.validDecision(request,
                new Decision(1L, "Invented Name", "Malick Fofana"))).isFalse();
        assertThat(TransferCandidateReviewService.validDecision(request,
                new Decision(1L, "Malick Fofana", "fabricated evidence"))).isFalse();
    }

    @Test
    void sharedNameWithoutUniqueClubEvidenceIsRejected() {
        assertThat(TransferCandidateReviewService.validDecision(
                request("M. Fofana is a target.", first, second),
                new Decision(1L, "Malick Fofana", "M. Fofana"))).isFalse();
    }

    @Test
    void acceptsSharedNameOnlyWithUniqueClubEvidence() {
        var supported = new Candidate(1L, "M. Fofana", List.of("Malick Fofana"), true);
        assertThat(TransferCandidateReviewService.validDecision(
                request("M. Fofana is a target.", supported, second),
                new Decision(1L, "Malick Fofana", "M. Fofana"))).isTrue();
    }

    @Test
    void abstentionDoesNotResolveAnEntity() {
        assertThat(TransferCandidateReviewService.validDecision(
                request("Malick Fofana is a target.", first),
                new Decision(null, null, null))).isFalse();
    }
}
