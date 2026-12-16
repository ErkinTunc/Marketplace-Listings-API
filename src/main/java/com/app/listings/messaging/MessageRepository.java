
package com.app.listings.messaging;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Provides persistence operations for conversation messages.
 */
public interface MessageRepository extends JpaRepository<MessageEntity, Long> {

    Optional<MessageEntity> findByMessageId(UUID messageId);

    default Optional<MessageEntity> findByMessageId(String messageId) {
        return findByMessageId(UUID.fromString(messageId));
    }
}
