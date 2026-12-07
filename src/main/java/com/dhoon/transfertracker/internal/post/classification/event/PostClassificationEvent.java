package com.dhoon.transfertracker.internal.post.classification.event;

import com.dhoon.transfertracker.internal.post.exception.InvalidPostIdException;

public record PostClassificationEvent(Long postId) {

    public PostClassificationEvent {
        if (postId == null || postId <= 0) {
            throw new InvalidPostIdException();
        }
    }
}
