
package com.app.listings.messaging.dto;

import com.app.listings.messaging.MessageStatus;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.Instant;
import java.util.UUID;

/**
 * Represents a message in a conversation thread.
 */
public record MessageThreadDto(
        UUID messageId,
        Long listingId,
        Long fromUserId,
        Long toUserId,
        UUID inReplyToMessageId,
        String body,
        MessageStatus status,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant sentAt) {
}
