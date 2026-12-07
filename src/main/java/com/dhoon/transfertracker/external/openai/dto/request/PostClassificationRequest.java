package com.dhoon.transfertracker.external.openai.dto.request;

public record PostClassificationRequest(Long postId, String content) {
}
