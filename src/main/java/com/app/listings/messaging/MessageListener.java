package com.app.listings.messaging;

import com.app.listings.messaging.mq.MqMessage;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.JacksonException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;

import java.time.Instant;

/**
 * Consumes messages from RabbitMQ and stores their delivery status.
 */
@Component
public class MessageListener {

    private final MessageRepository messageRepository;
    private final JsonMapper jsonMapper;

    private static final Logger log = LoggerFactory.getLogger(MessageListener.class);

    public MessageListener(MessageRepository messageRepository, JsonMapper jsonMapper) {
        this.messageRepository = messageRepository;
        this.jsonMapper = jsonMapper;
    }

    /**
     * Processes a message received from the main queue.
     * Validates the message and rejects invalid payloads without requeuing them.
     * Creates or updates the message with DELIVERED status.
     *
     * @param body the message JSON payload
     */
    @RabbitListener(queues = "listings.messages")
    public void onMessage(
            String body,
            @Header(AmqpHeaders.REDELIVERED) boolean redelivered) {

        MqMessage mqMessage;

        if (body == null || body.isBlank()) {
            log.warn("Rejected message: empty payload");
            throw new AmqpRejectAndDontRequeueException("Invalid message payload");
        }

        try {
            mqMessage = jsonMapper.readValue(body, MqMessage.class);
        } catch (JacksonException e) {
            log.warn("Rejected message: invalid JSON payload");
            throw new AmqpRejectAndDontRequeueException("Invalid message payload");
        }

        if (mqMessage == null
                || mqMessage.messageId() == null
                || mqMessage.listingId() == null
                || mqMessage.fromUserId() == null
                || mqMessage.toUserId() == null
                || mqMessage.body() == null
                || mqMessage.body().isBlank()
                || mqMessage.sentAt() == null) {

            log.warn("Rejected message: missing required envelope fields");
            throw new AmqpRejectAndDontRequeueException("Invalid message payload");
        }

        log.info(
                "Received message messageId={} redelivered={}",
                mqMessage.messageId(),
                redelivered
        );

        Instant deliveredAt = Instant.now();

        MessageEntity message = messageRepository
                .findByMessageId(mqMessage.messageId())
                .orElseGet(() -> new MessageEntity()
                        .withMessageId(mqMessage.messageId())
                        .withListingId(mqMessage.listingId())
                        .withFromUserId(mqMessage.fromUserId())
                        .withToUserId(mqMessage.toUserId())
                        .withInReplyToMessageId(mqMessage.inReplyToMessageId())
                        .withBody(mqMessage.body())
                        .withSentAt(mqMessage.sentAt()));

        if (message.getStatus() != MessageStatus.DELIVERED) {
            message.withStatus(MessageStatus.DELIVERED)
                .withDeliveredAt(deliveredAt);

            messageRepository.save(message);
        }
    }
}
