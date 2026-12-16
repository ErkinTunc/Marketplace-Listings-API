
package com.app.listings.messaging;

import com.app.listings.messaging.dto.MessageResponseDto;

import com.app.listings.messaging.dto.MessageThreadDto;

import java.util.List;

/**
 * Application contract for message submission and retrieval.
 */
public interface MessageService {

    /**
     * Validates, persists and publishes a conversation message.
     *
     * @param listingId the listing identifier
     * @param callerId  the authenticated sender identifier
     * @param inReplyTo the optional referenced message identifier
     * @param body      the message content
     * @return the submission result
     */
    MessageResponseDto send(
            Long listingId,
            Long callerId,
            String inReplyTo,
            String body);

    /**
     * Returns the conversation messages visible to the caller.
     */
    List<MessageThreadDto> readThread(
            Long listingId,
            Long callerId);
}
