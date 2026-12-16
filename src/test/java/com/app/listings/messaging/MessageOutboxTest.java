
package com.app.listings.messaging;

import com.app.listings.messaging.mq.MqMessage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Message Outbox Unit Tests")
class MessageOutboxTest {

    // --------------------- Attributes -----------------

    private static final UUID MESSAGE_ID = UUID.randomUUID();

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private JsonMapper jsonMapper;
    private MessageOutbox outbox;

    // --------------------- Setup -----------------

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();

        outbox = new MessageOutbox(
                messageRepository,
                rabbitTemplate,
                jsonMapper);
    }

    // --------------------- Publication Tests -----------------

    @Test
    @DisplayName("Should claim a pending message before publishing")
    void shouldClaimBeforePublishing() {

        // Arrange
        stubPendingMessage();

        when(messageRepository.markSentIfPending(MESSAGE_ID))
                .thenReturn(1);

        // Act
        outbox.publishPendingMessages();

        // Assert
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);

        InOrder order = inOrder(
                messageRepository, rabbitTemplate);

        order.verify(messageRepository)
                .findByStatusOrderBySentAtAscIdAsc(
                        MessageStatus.PENDING);

        order.verify(messageRepository)
                .markSentIfPending(MESSAGE_ID);

        order.verify(rabbitTemplate)
                .convertAndSend(
                        eq("listings.messages"),
                        captor.capture());

        MqMessage published = jsonMapper.readValue(
                captor.getValue(), MqMessage.class);

        assertThat(published.messageId())
                .isEqualTo(MESSAGE_ID);

        verify(messageRepository, never())
                .revertToPendingIfSent(any(UUID.class));
    }

    @Test
    @DisplayName("Should skip a message already claimed")
    void shouldSkipAlreadyClaimedMessage() {

        // Arrange
        stubPendingMessage();

        when(messageRepository.markSentIfPending(MESSAGE_ID))
                .thenReturn(0);

        // Act
        outbox.publishPendingMessages();

        // Assert
        verify(messageRepository)
                .markSentIfPending(MESSAGE_ID);

        verifyNoInteractions(rabbitTemplate);

        verify(messageRepository, never())
                .revertToPendingIfSent(any(UUID.class));
    }

    @Test
    @DisplayName("Should revert a message when publication fails")
    void shouldRevertWhenPublicationFails() {

        // Arrange
        stubPendingMessage();

        when(messageRepository.markSentIfPending(MESSAGE_ID))
                .thenReturn(1);

        doThrow(new AmqpException("Broker unavailable"))
                .when(rabbitTemplate)
                .convertAndSend(
                        eq("listings.messages"), anyString());

        // Act
        outbox.publishPendingMessages();

        // Assert
        InOrder order = inOrder(
                messageRepository, rabbitTemplate);

        order.verify(messageRepository)
                .markSentIfPending(MESSAGE_ID);

        order.verify(rabbitTemplate)
                .convertAndSend(
                        eq("listings.messages"), anyString());

        order.verify(messageRepository)
                .revertToPendingIfSent(MESSAGE_ID);
    }

    // --------------------- Fixtures -----------------

    private void stubPendingMessage() {

        MessageEntity message = new MessageEntity()
                .withMessageId(MESSAGE_ID)
                .withListingId(1L)
                .withFromUserId(2L)
                .withToUserId(1L)
                .withBody("Is it still available?")
                .withStatus(MessageStatus.PENDING)
                .withSentAt(Instant.parse("2026-01-01T10:00:00Z"));

        when(messageRepository
                .findByStatusOrderBySentAtAscIdAsc(
                        MessageStatus.PENDING))
                .thenReturn(List.of(message));
    }
}
