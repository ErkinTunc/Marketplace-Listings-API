
package com.app.listings.messaging;

import com.app.listings.messaging.dto.MessageResponseDto;
import com.app.listings.messaging.exception.InvalidMessageException;
import com.app.listings.messaging.mq.MqMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.amqp.rabbit.core.RabbitTemplate;

import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Message Service Unit Tests")
class MessageServiceTest {

    // --------------------- Constants -----------------

    private static final Long LISTING_ID = 1L;
    private static final Long BUYER_ID = 2L;
    private static final Long SELLER_ID = 1L;
    private static final String BODY = "Is it still available?";

    // --------------------- Dependencies -----------------

    @Mock
    private MessageRecipientResolver recipientResolver;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private JsonMapper jsonMapper;
    private MessageService service;

    // --------------------- Setup -----------------

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();

        service = new MessageServiceImpl(
                recipientResolver,
                messageRepository,
                rabbitTemplate,
                jsonMapper);
    }

    // --------------------- Publication Tests -----------------

    /**
     * Verifies persistence before publication and ensures
     * that the entity, broker envelope and response share
     * the same business identifier.
     */
    @Test
    @DisplayName("Should persist a message before publishing it")
    void shouldPersistBeforePublishing() {

        // Arrange
        when(recipientResolver.resolve(
                LISTING_ID, BUYER_ID, null))
                .thenReturn(SELLER_ID);

        // Act
        MessageResponseDto response = service.send(
                LISTING_ID, BUYER_ID, null, BODY);

        // Assert
        ArgumentCaptor<MessageEntity> entityCaptor = ArgumentCaptor.forClass(MessageEntity.class);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);

        InOrder order = inOrder(
                messageRepository, rabbitTemplate);

        order.verify(messageRepository)
                .saveAndFlush(entityCaptor.capture());

        order.verify(rabbitTemplate)
                .convertAndSend(
                        eq("listings.messages"),
                        jsonCaptor.capture());

        MessageEntity saved = entityCaptor.getValue();

        MqMessage published = jsonMapper.readValue(
                jsonCaptor.getValue(), MqMessage.class);

        assertThat(response.messageId())
                .isEqualTo(saved.getMessageId());

        assertThat(response.status())
                .isEqualTo(MessageStatus.SENT);

        assertThat(saved.getStatus())
                .isEqualTo(MessageStatus.SENT);

        assertThat(published.messageId())
                .isEqualTo(saved.getMessageId());

        assertThat(published.listingId())
                .isEqualTo(LISTING_ID);

        assertThat(published.fromUserId())
                .isEqualTo(BUYER_ID);

        assertThat(published.toUserId())
                .isEqualTo(SELLER_ID);

        assertThat(published.body()).isEqualTo(BODY);

        assertThat(published.sentAt())
                .isEqualTo(saved.getSentAt());

        assertThat(published.inReplyToMessageId())
                .isNull();
    }

    // --------------------- Validation Tests -----------------

    @Test
    @DisplayName("Should not persist or publish an invalid message")
    void shouldRejectInvalidMessage() {

        // Arrange
        when(recipientResolver.resolve(
                LISTING_ID, SELLER_ID, null))
                .thenThrow(new InvalidMessageException(
                        "toUserId",
                        "Cannot send a message to yourself"));

        // Act & Assert
        assertThrows(
                InvalidMessageException.class,
                () -> service.send(
                        LISTING_ID, SELLER_ID, null, BODY));

        verifyNoInteractions(
                messageRepository, rabbitTemplate);
    }

    @Test
    @DisplayName("Should reject a blank message body")
    void shouldRejectBlankBody() {

        // Act & Assert
        assertThrows(
                InvalidMessageException.class,
                () -> service.send(
                        LISTING_ID, BUYER_ID, null, " "));

        verifyNoInteractions(
                recipientResolver,
                messageRepository,
                rabbitTemplate);
    }

    // --------------------- Persistence Failure Tests -----------------

    @Test
    @DisplayName("Should not publish when persistence fails")
    void shouldNotPublishWhenPersistenceFails() {

        // Arrange
        when(recipientResolver.resolve(
                LISTING_ID, BUYER_ID, null))
                .thenReturn(SELLER_ID);

        when(messageRepository.saveAndFlush(
                any(MessageEntity.class)))
                .thenThrow(new IllegalStateException(
                        "Persistence failed"));

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                () -> service.send(
                        LISTING_ID, BUYER_ID, null, BODY));

        verifyNoInteractions(rabbitTemplate);
    }
}
