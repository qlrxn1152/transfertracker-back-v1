package com.dhoon.transfertracker.internal.post.query.controller;

import com.dhoon.transfertracker.internal.post.query.dto.request.PostSearchCondition;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostResponse;
import com.dhoon.transfertracker.internal.post.query.dto.response.PostSliceResponse;
import com.dhoon.transfertracker.internal.post.query.service.PostQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping("/api/posts")
public class PostQueryController {

    private final PostQueryService postQueryService;

    @GetMapping("/{postId}")
    public ResponseEntity<PostResponse> getPost(@Positive @PathVariable Long postId) {
        PostResponse response = postQueryService.getPost(postId);

        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<PostSliceResponse> getPosts(@Valid @ModelAttribute PostSearchCondition condition, @Min(0) @RequestParam(defaultValue = "0") int page) {
        PostSliceResponse response = postQueryService.getPosts(condition, page);

        return ResponseEntity.ok(response);
    }


}
