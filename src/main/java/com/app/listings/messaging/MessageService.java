
package com.app.listings.messaging;

import com.app.listings.messaging.dto.MessageResponseDto;

/**
 * Application contract for message submission.
 */
public interface MessageService {

    /**
     * Validates, persists and publishes a conversation message.
     *
     * @param listingId the listing identifier
     * @param callerId the authenticated sender identifier
     * @param inReplyTo the optional referenced message identifier
     * @param body the message content
     * @return the submission result
     */
    MessageResponseDto send(
            Long listingId,
            Long callerId,
            String inReplyTo,
            String body);
}
