package com.dhoon.transfertracker.internal.core.classification.event;

public record CorePostClassificationEvent(Long postId) {

    public CorePostClassificationEvent {
        if (postId == null || postId <= 0) {
            throw new IllegalArgumentException("게시물 ID 가 올바르지 않습니다.");
        }
    }
}
