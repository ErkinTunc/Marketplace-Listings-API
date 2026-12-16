
package com.app.listings.messaging;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
