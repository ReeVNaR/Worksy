package com.worksy.modules.feed.controller;

import com.worksy.common.api.ApiResponse;
import com.worksy.modules.feed.dto.ReactionRequest;
import com.worksy.modules.feed.dto.ReactionSummaryResponse;
import com.worksy.modules.feed.entity.ReactionType;
import com.worksy.modules.feed.service.ReactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for reacting to social feed posts.
 */
@RestController
@RequestMapping("/api/v1/posts/{postId}/reactions")
@RequiredArgsConstructor
public class ReactionController {

    private final ReactionService reactionService;

    @PostMapping
    public ResponseEntity<ApiResponse<ReactionSummaryResponse>> addReaction(
            @PathVariable Long postId,
            @RequestBody(required = false) ReactionRequest request,
            Authentication authentication
    ) {
        ReactionType type = request != null ? request.reactionType() : null;
        ReactionSummaryResponse summary = reactionService.addReaction(postId, type, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Reaction added successfully", summary));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<ReactionSummaryResponse>> upsertReaction(
            @PathVariable Long postId,
            @RequestBody(required = false) ReactionRequest request,
            Authentication authentication
    ) {
        ReactionType type = request != null ? request.reactionType() : null;
        ReactionSummaryResponse summary = reactionService.upsertReaction(postId, type, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Reaction updated successfully", summary));
    }

    @DeleteMapping
    public ResponseEntity<ApiResponse<ReactionSummaryResponse>> removeReaction(
            @PathVariable Long postId,
            Authentication authentication
    ) {
        ReactionSummaryResponse summary = reactionService.removeReaction(postId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok("Reaction removed successfully", summary));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ReactionSummaryResponse>> getReactions(
            @PathVariable Long postId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                reactionService.getReactionSummary(postId, authentication.getName())));
    }
}
