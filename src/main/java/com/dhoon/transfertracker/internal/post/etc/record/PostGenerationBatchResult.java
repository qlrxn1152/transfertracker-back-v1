package com.dhoon.transfertracker.internal.post.etc.record;

import java.util.List;

public record PostGenerationBatchResult (
        List<PostGenerationResult> posts
){
}
