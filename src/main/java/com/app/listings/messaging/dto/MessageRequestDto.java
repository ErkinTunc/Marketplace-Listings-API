
package com.app.listings.messaging.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Represents the client input for opening or replying
 * to a conversation.
 */
public record MessageRequestDto(

        @NotBlank
        String body,

        String inReplyTo

) {
}
