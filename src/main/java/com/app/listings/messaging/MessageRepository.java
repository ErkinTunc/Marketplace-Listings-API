
package com.app.listings.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Provides persistence operations for conversation messages.
 */
public interface MessageRepository
        extends JpaRepository<MessageEntity, Long> {

    // --------------------- Message Lookup -----------------

    Optional<MessageEntity> findByMessageId(UUID messageId);

    default Optional<MessageEntity> findByMessageId(String messageId) {
        return findByMessageId(UUID.fromString(messageId));
    }

    // --------------------- Conversation Retrieval -----------------

    List<MessageEntity> findByListingIdOrderBySentAtAscIdAsc(
            Long listingId);

    /**
     * Retrieves messages in which the caller participated,
     * restricted to the specified listing.
     */
    @Query("""
            SELECT m FROM MessageEntity m
            WHERE m.listingId = :listingId
                AND (m.fromUserId = :callerId
                OR m.toUserId = :callerId)
            ORDER BY m.sentAt ASC, m.id ASC
            """)
    List<MessageEntity> findParticipantMessages(
            @Param("listingId") Long listingId,
            @Param("callerId") Long callerId);

    // --------------------- Outbox Retrieval -----------------

    List<MessageEntity> findByStatusOrderBySentAtAscIdAsc(
            MessageStatus status);

    // --------------------- Status Management -----------------

    /**
     * Transitions a message from PENDING to SENT without
     * overwriting a status already updated by the consumer.
     *
     * @return the number of updated rows
     */
    @Modifying
    @Transactional
    @Query("""
            UPDATE MessageEntity m
            SET m.status = com.app.listings.messaging.MessageStatus.SENT
            WHERE m.messageId = :messageId
            AND m.status = com.app.listings.messaging.MessageStatus.PENDING
            """)
    int markSentIfPending(@Param("messageId") UUID messageId);

    /**
     * Returns a message to PENDING after a failed publication,
     * without overwriting a delivered message.
     *
     * @return the number of updated rows
     */
    @Modifying
    @Transactional
    @Query("""
            UPDATE MessageEntity m
            SET m.status = com.app.listings.messaging.MessageStatus.PENDING
            WHERE m.messageId = :messageId
            AND m.status = com.app.listings.messaging.MessageStatus.SENT
            """)
    int revertToPendingIfSent(@Param("messageId") UUID messageId);

}
