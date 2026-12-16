
package com.app.listings.messaging;

import com.app.listings.application.service.ListingService;
import com.app.listings.domain.entity.Listing;
import com.app.listings.messaging.exception.InvalidMessageException;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

/**
 * Resolves message recipients and enforces conversation
 * business rules before persistence and publication.
 */
@Component
public class MessageRecipientResolver {

    //--------------------- Attributes -----------------

    private final ListingService listingService;
    private final MessageRepository messageRepository;

    //--------------------- Constructor -----------------

    public MessageRecipientResolver(
            ListingService listingService,
            MessageRepository messageRepository) {

        this.listingService = listingService;
        this.messageRepository = messageRepository;
    }

    //--------------------- Recipient Resolution -----------------

    /**
     * Resolves the recipient of an opening or reply message.
     *
     * Opening messages target the listing owner.
     * Replies target the sender of the referenced message.
     *
     * @param listingId the listing identifier
     * @param callerId the authenticated sender identifier
     * @param inReplyTo the optional referenced message UUID
     * @return the resolved recipient identifier
     * @throws InvalidMessageException if a conversation rule is violated
     */
    @Transactional(readOnly = true)
    public Long resolve(
            Long listingId,
            Long callerId,
            String inReplyTo) {

        Listing listing = listingService.findById(
                listingId, callerId);

        Long recipientId;

        if (inReplyTo == null) {
            recipientId = listing.getOwner().getId();
        } else {
            recipientId = resolveReplyRecipient(
                    listingId, callerId, inReplyTo);
        }

        if (Objects.equals(callerId, recipientId)) {
            throw new InvalidMessageException(
                    "toUserId",
                    "Cannot send a message to yourself");
        }

        return recipientId;
    }

    //--------------------- Reply Validation -----------------

    /**
     * Validates the referenced message and resolves its sender
     * as the recipient of the reply.
     *
     * The message must belong to the requested listing,
     * and the caller must participate in the conversation.
     */
    private Long resolveReplyRecipient(
            Long listingId,
            Long callerId,
            String inReplyTo) {

        UUID replyId = parseReplyId(inReplyTo);

        MessageEntity previousMessage = messageRepository
                .findByMessageId(replyId)
                .orElseThrow(() -> new InvalidMessageException(
                        "inReplyTo",
                        "Referenced message does not exist"));

        if (!Objects.equals(
                previousMessage.getListingId(), listingId)) {

            throw new InvalidMessageException(
                    "inReplyTo",
                    "Referenced message belongs to another listing");
        }

        if (!Objects.equals(
                previousMessage.getFromUserId(), callerId)
                && !Objects.equals(
                previousMessage.getToUserId(), callerId)) {

            throw new InvalidMessageException(
                    "inReplyTo",
                    "Caller is not a conversation participant");
        }

        return previousMessage.getFromUserId();
    }

    //--------------------- UUID Validation -----------------

    /**
     * Converts a client-provided reply identifier into a UUID.
     * Invalid identifiers are reported as business validation errors.
     */
    private UUID parseReplyId(String inReplyTo) {
        try {
            return UUID.fromString(inReplyTo);
        } catch (IllegalArgumentException ex) {
            throw new InvalidMessageException(
                    "inReplyTo",
                    "Invalid message identifier");
        }
    }
}
