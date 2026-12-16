
package com.app.listings.messaging.mq;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.UUID;

/**
 * Defines the shared JSON contract between the message
 * producer and consumer.
 *
 * Independent of the JPA persistence model.
 */
public record MqMessage(

        UUID messageId,
        Long listingId,
        Long fromUserId,
        Long toUserId,

        @JsonInclude(JsonInclude.Include.ALWAYS)
        UUID inReplyToMessageId,

        String body,

        @JsonFormat(shape = JsonFormat.Shape.STRING)
        Instant sentAt

) {
}
