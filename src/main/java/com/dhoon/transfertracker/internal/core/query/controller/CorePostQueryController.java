package com.dhoon.transfertracker.internal.core.query.controller;

import com.dhoon.transfertracker.internal.core.query.dto.request.CorePostSearchCondition;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostResponse;
import com.dhoon.transfertracker.internal.core.query.dto.response.CorePostSliceResponse;
import com.dhoon.transfertracker.internal.core.query.service.CorePostQueryService;
import com.dhoon.transfertracker.internal.post.domain.PostJournalist;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/core/posts")
public class CorePostQueryController {

    private final CorePostQueryService corePostQueryService;

    @GetMapping("/{postId}")
    public ResponseEntity<CorePostResponse> getPost(@Positive @PathVariable Long postId) {
        CorePostResponse response = corePostQueryService.getPost(postId);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<CorePostSliceResponse> getPosts(@ModelAttribute CorePostSearchCondition condition, @Min(0) @RequestParam(defaultValue = "0") int page) {
        CorePostSliceResponse response = corePostQueryService.getPosts(condition, page);

        return ResponseEntity.ok(response);
    }
}
