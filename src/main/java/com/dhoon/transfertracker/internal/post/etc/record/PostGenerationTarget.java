package com.dhoon.transfertracker.internal.post.etc.record;

public record PostGenerationTarget(
        String externalPostId,
        String journalistName,
        String content
) {
}
