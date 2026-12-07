package com.dhoon.transfertracker.internal.post.etc.record;

import java.util.List;

public final class TransferCandidateReview {
    private TransferCandidateReview() {}
    public record Candidate(Long id, String name, List<String> aliases, boolean originEvidence) {}
    public record Request(Long postId, String article, String entityType, String extractedName,
                          List<Candidate> candidates) {}
    public record Decision(Long selectedId, String canonicalName, String articleEvidence) {}
}
