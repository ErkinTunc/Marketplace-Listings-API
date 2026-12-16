
package com.app.listings.messaging;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Represents a conversation message and its delivery state.
 */
@Entity
@Table(name = "message")
public class MessageEntity {

    // ------------- Attributes -------------------

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false, unique = true)
    private UUID messageId;

    @Column(name = "listing_id", nullable = false)
    private Long listingId;

    @Column(name = "from_user_id", nullable = false)
    private Long fromUserId;

    @Column(name = "to_user_id", nullable = false)
    private Long toUserId;

    @Column(name = "in_reply_to_message_id")
    private UUID inReplyToMessageId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MessageStatus status;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    // ------------- Constructor -------------------

    public MessageEntity() {
    }

    // ------------- Getters/Setters -------------------

    public Long getId() {
        return id;
    }

    public UUID getMessageId() {
        return messageId;
    }

    public MessageEntity withMessageId(UUID messageId) {
        this.messageId = messageId;
        return this;
    }

    public Long getListingId() {
        return listingId;
    }

    public MessageEntity withListingId(Long listingId) {
        this.listingId = listingId;
        return this;
    }

    public Long getFromUserId() {
        return fromUserId;
    }

    public MessageEntity withFromUserId(Long fromUserId) {
        this.fromUserId = fromUserId;
        return this;
    }

    public Long getToUserId() {
        return toUserId;
    }

    public MessageEntity withToUserId(Long toUserId) {
        this.toUserId = toUserId;
        return this;
    }

    public UUID getInReplyToMessageId() {
        return inReplyToMessageId;
    }

    public MessageEntity withInReplyToMessageId(UUID inReplyToMessageId) {
        this.inReplyToMessageId = inReplyToMessageId;
        return this;
    }

    public String getBody() {
        return body;
    }

    public MessageEntity withBody(String body) {
        this.body = body;
        return this;
    }

    public MessageStatus getStatus() {
        return status;
    }

    public MessageEntity withStatus(MessageStatus status) {
        this.status = status;
        return this;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public MessageEntity withSentAt(Instant sentAt) {
        this.sentAt = sentAt;
        return this;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public MessageEntity withDeliveredAt(Instant deliveredAt) {
        this.deliveredAt = deliveredAt;
        return this;
    }
}
