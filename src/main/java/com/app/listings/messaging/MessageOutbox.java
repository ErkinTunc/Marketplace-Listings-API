
package com.app.listings.messaging;

import com.app.listings.messaging.mq.MqMessage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.UUID;

/**
 * Retries pending messages through an atomic claim
 * before publishing them to RabbitMQ.
 */
@Component
public class MessageOutbox {

    // --------------------- Attributes -----------------

    private static final Logger log = LoggerFactory.getLogger(MessageOutbox.class);

    private final MessageRepository messageRepository;
    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    // --------------------- Constructor -----------------

    public MessageOutbox(
            MessageRepository messageRepository,
            RabbitTemplate rabbitTemplate,
            JsonMapper jsonMapper) {

        this.messageRepository = messageRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.jsonMapper = jsonMapper;
    }

    // --------------------- Outbox Processing -----------------

    @Scheduled(fixedDelayString = "${listings.messaging.outbox.interval-ms:5000}")
    public void publishPendingMessages() {

        List<MessageEntity> pendingMessages = messageRepository
                .findByStatusOrderBySentAtAscIdAsc(
                        MessageStatus.PENDING);

        for (MessageEntity message : pendingMessages) {

            UUID messageId = message.getMessageId();

            int affected = messageRepository
                    .markSentIfPending(messageId);

            if (affected == 0) {
                continue;
            }

            try {
                String jsonBody = jsonMapper.writeValueAsString(
                        MqMessage.fromEntity(message));

                rabbitTemplate.convertAndSend(
                        "listings.messages", jsonBody);

                log.info("Outbox published messageId={}", messageId);

            } catch (AmqpException | JacksonException ex) {

                messageRepository.revertToPendingIfSent(messageId);

                log.warn(
                        "Outbox retry required for messageId={}, reason={}",
                        messageId,
                        ex.getClass().getSimpleName());
            }
        }
    }
}
