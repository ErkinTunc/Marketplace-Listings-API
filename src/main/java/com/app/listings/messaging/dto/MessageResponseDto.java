
package com.app.listings.messaging.dto;

import com.app.listings.messaging.MessageStatus;

import java.util.UUID;

/**
 * Represents the result of a message submission.
 */
public record MessageResponseDto(
        UUID messageId,
        MessageStatus status
) {
}
