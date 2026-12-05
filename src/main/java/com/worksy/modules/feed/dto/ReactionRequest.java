package com.worksy.modules.feed.dto;

import com.worksy.modules.feed.entity.ReactionType;

/**
 * Payload for reacting to a post; defaults to {@link ReactionType#LIKE} when omitted.
 */
public record ReactionRequest(
        ReactionType reactionType
) {
}
