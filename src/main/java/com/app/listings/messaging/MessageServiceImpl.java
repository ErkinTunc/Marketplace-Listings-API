
package com.app.listings.messaging;

import com.app.listings.messaging.dto.MessageResponseDto;
import com.app.listings.messaging.exception.InvalidMessageException;
import com.app.listings.messaging.mq.MqMessage;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import com.app.listings.application.service.ListingService;
import com.app.listings.domain.entity.Listing;
import com.app.listings.messaging.dto.MessageThreadDto;

import org.springframework.transaction.annotation.Transactional;

import com.app.listings.messaging.exception.BrokerUnavailableException;
import org.springframework.amqp.AmqpException;

import java.util.List;
import java.util.Objects;

import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Coordinates message submission and conversation retrieval.
 */
@Service
public class MessageServiceImpl implements MessageService {

    // --------------------- Attributes -----------------

    private final MessageRecipientResolver recipientResolver;
    private final MessageRepository messageRepository;
    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;
    private final ListingService listingService;

    // --------------------- Constructor -----------------

    public MessageServiceImpl(
            MessageRecipientResolver recipientResolver,
            MessageRepository messageRepository,
            RabbitTemplate rabbitTemplate,
            JsonMapper jsonMapper,
            ListingService listingService) {

        this.recipientResolver = recipientResolver;
        this.messageRepository = messageRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.jsonMapper = jsonMapper;
        this.listingService = listingService;
    }

    // --------------------- Message Submission -----------------

    /**
     * Persists the message before publishing its JSON envelope.
     *
     * This method intentionally does not open a transaction
     * around both operations. The repository transaction must
     * complete before RabbitMQ publication.
     */
    @Override
    public MessageResponseDto send(
            Long listingId,
            Long callerId,
            String inReplyTo,
            String body) {

        if (body == null || body.isBlank()) {
            throw new InvalidMessageException(
                    "body",
                    "Message body must not be blank");
        }

        Long recipientId = recipientResolver.resolve(
                listingId, callerId, inReplyTo);

        UUID replyId = inReplyTo == null
                ? null
                : UUID.fromString(inReplyTo);

        MessageEntity message = new MessageEntity()
                .withMessageId(UUID.randomUUID())
                .withListingId(listingId)
                .withFromUserId(callerId)
                .withToUserId(recipientId)
                .withInReplyToMessageId(replyId)
                .withBody(body)
                .withStatus(MessageStatus.SENT)
                .withSentAt(Instant.now()
                        .truncatedTo(ChronoUnit.MICROS));

        String jsonBody = jsonMapper.writeValueAsString(
                toMqMessage(message));

        messageRepository.saveAndFlush(message);

        try {
            rabbitTemplate.convertAndSend(
                    "listings.messages", jsonBody);
        } catch (AmqpException ex) {
            messageRepository.delete(message);

            throw new BrokerUnavailableException(
                    "RabbitMQ is unavailable. Please try again later.",
                    ex);
        }

        return new MessageResponseDto(
                message.getMessageId(),
                message.getStatus());
    }

    // --------------------- Conversation Retrieval -----------------

    /**
     * Returns the entire thread to the listing owner,
     * or only the caller's messages to a participant.
     */
    @Override
    @Transactional(readOnly = true)
    public List<MessageThreadDto> readThread(
            Long listingId,
            Long callerId) {

        Listing listing = listingService.findById(
                listingId, callerId);

        List<MessageEntity> messages;

        if (Objects.equals(listing.getOwner().getId(), callerId)) {

            messages = messageRepository
                    .findByListingIdOrderBySentAtAscIdAsc(listingId);

        } else {

            messages = messageRepository
                    .findParticipantMessages(listingId, callerId);
        }

        return messages.stream()
                .map(this::toThreadDto)
                .toList();
    }

    // --------------------- Mapping -----------------

    /**
     * Converts a message entity into the shared
     * producer-consumer wire contract.
     */
    private MqMessage toMqMessage(MessageEntity message) {
        return new MqMessage(
                message.getMessageId(),
                message.getListingId(),
                message.getFromUserId(),
                message.getToUserId(),
                message.getInReplyToMessageId(),
                message.getBody(),
                message.getSentAt());
    }

    private MessageThreadDto toThreadDto(MessageEntity message) {
        return new MessageThreadDto(
                message.getMessageId(),
                message.getListingId(),
                message.getFromUserId(),
                message.getToUserId(),
                message.getInReplyToMessageId(),
                message.getBody(),
                message.getStatus(),
                message.getSentAt());
    }

}
