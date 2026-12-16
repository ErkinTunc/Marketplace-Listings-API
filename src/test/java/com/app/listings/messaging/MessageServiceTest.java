package com.app.listings.messaging;

import com.app.listings.application.service.ListingService;
import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.entity.User;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.messaging.dto.MessageResponseDto;
import com.app.listings.messaging.dto.MessageThreadDto;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.app.listings.messaging.exception.BrokerUnavailableException;
import org.springframework.amqp.AmqpException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Message Service Unit Tests")
class MessageServiceTest {

    // ------------- Constants -------------------

    private static final Long LISTING_ID = 1L;

    private static final Long SELLER_ID = 1L;
    private static final Long BUYER_ID = 2L;
    private static final Long STRANGER_ID = 3L;

    private static final String BODY = "Is it still available?";

    private static final Instant SENT_AT = Instant.parse("2026-01-01T10:00:00Z");

    // ------------- Dependencies -------------------

    @Mock
    private MessageRecipientResolver recipientResolver;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private ListingService listingService;

    private JsonMapper jsonMapper;
    private MessageService service;

    // ------------- Setup -------------------

    @BeforeEach
    void setUp() {
        jsonMapper = JsonMapper.builder().build();

        service = new MessageServiceImpl(
                recipientResolver,
                messageRepository,
                rabbitTemplate,
                jsonMapper,
                listingService);
    }

    // ------------- Message Publication Tests -------------------

    @Test
    @DisplayName("Should persist a pending message before publishing it")
    void shouldPersistBeforePublishing() {

        // Arrange
        stubRecipientResolution();

        when(messageRepository.markSentIfPending(any(UUID.class)))
                .thenReturn(1);

        // Act
        MessageResponseDto response = service.send(
                LISTING_ID, BUYER_ID, null, BODY);

        // Assert
        ArgumentCaptor<MessageEntity> entityCaptor = ArgumentCaptor.forClass(MessageEntity.class);

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);

        InOrder order = inOrder(messageRepository, rabbitTemplate);

        order.verify(messageRepository)
                .saveAndFlush(entityCaptor.capture());

        order.verify(rabbitTemplate)
                .convertAndSend(
                        eq("listings.messages"),
                        jsonCaptor.capture());

        MessageEntity saved = entityCaptor.getValue();

        order.verify(messageRepository)
                .markSentIfPending(saved.getMessageId());

        MqMessage published = jsonMapper.readValue(
                jsonCaptor.getValue(), MqMessage.class);

        assertThat(response.messageId())
                .isEqualTo(saved.getMessageId());

        assertThat(response.status())
                .isEqualTo(MessageStatus.SENT);

        assertThat(saved.getStatus())
                .isEqualTo(MessageStatus.PENDING);

        assertThat(published.messageId())
                .isEqualTo(saved.getMessageId());

        assertThat(published.listingId()).isEqualTo(LISTING_ID);
        assertThat(published.fromUserId()).isEqualTo(BUYER_ID);
        assertThat(published.toUserId()).isEqualTo(SELLER_ID);
        assertThat(published.body()).isEqualTo(BODY);
        assertThat(published.sentAt()).isEqualTo(saved.getSentAt());
        assertThat(published.inReplyToMessageId()).isNull();

        verifyNoMoreInteractions(messageRepository);
    }

    @Test
    @DisplayName("Should not publish when persistence fails")
    void shouldNotPublishWhenPersistenceFails() {

        // Arrange
        stubRecipientResolution();

        when(messageRepository.saveAndFlush(any(MessageEntity.class)))
                .thenThrow(new IllegalStateException("Persistence failed"));

        // Act & Assert
        assertThrows(
                IllegalStateException.class,
                () -> service.send(
                        LISTING_ID, BUYER_ID, null, BODY));

        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("Should keep the message pending when publication fails")
    void shouldKeepMessagePendingWhenPublicationFails() {

        // Arrange
        stubRecipientResolution();

        doThrow(new AmqpException("Broker unavailable"))
                .when(rabbitTemplate)
                .convertAndSend(eq("listings.messages"), anyString());

        // Act
        MessageResponseDto response = service.send(
                LISTING_ID, BUYER_ID, null, BODY);

        // Assert
        ArgumentCaptor<MessageEntity> captor = ArgumentCaptor.forClass(MessageEntity.class);

        InOrder order = inOrder(messageRepository, rabbitTemplate);

        order.verify(messageRepository)
                .saveAndFlush(captor.capture());

        order.verify(rabbitTemplate)
                .convertAndSend(eq("listings.messages"), anyString());

        MessageEntity saved = captor.getValue();

        assertThat(response.messageId())
                .isEqualTo(saved.getMessageId());

        assertThat(response.status())
                .isEqualTo(MessageStatus.PENDING);

        assertThat(saved.getStatus())
                .isEqualTo(MessageStatus.PENDING);

        verifyNoMoreInteractions(messageRepository);
    }

    // ------------- Message Validation Tests -------------------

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

    // ------------- Owner Thread Retrieval Tests -------------------

    @Test
    @DisplayName("Should return the entire thread to the listing owner")
    void shouldReturnEntireThreadToOwner() {

        // Arrange
        stubListingFor(SELLER_ID);

        MessageEntity first = createMessage(BUYER_ID, SELLER_ID);
        MessageEntity second = createMessage(STRANGER_ID, SELLER_ID);

        when(messageRepository
                .findByListingIdOrderBySentAtAscIdAsc(LISTING_ID))
                .thenReturn(List.of(first, second));

        // Act
        List<MessageThreadDto> result = service.readThread(LISTING_ID, SELLER_ID);

        // Assert
        assertThat(result)
                .extracting(MessageThreadDto::messageId)
                .containsExactly(
                        first.getMessageId(),
                        second.getMessageId());

        verify(messageRepository)
                .findByListingIdOrderBySentAtAscIdAsc(LISTING_ID);

        verifyNoOtherThreadInteractions();
    }

    // ------------- Participant Thread Retrieval Tests -------------------

    @Test
    @DisplayName("Should return only the participant's messages")
    void shouldReturnParticipantMessages() {

        // Arrange
        stubListingFor(BUYER_ID);

        MessageEntity message = createMessage(BUYER_ID, SELLER_ID);

        when(messageRepository
                .findParticipantMessages(LISTING_ID, BUYER_ID))
                .thenReturn(List.of(message));

        // Act
        List<MessageThreadDto> result = service.readThread(LISTING_ID, BUYER_ID);

        // Assert
        assertThat(result).hasSize(1);

        MessageThreadDto dto = result.getFirst();

        assertThat(dto.messageId()).isEqualTo(message.getMessageId());
        assertThat(dto.listingId()).isEqualTo(LISTING_ID);
        assertThat(dto.fromUserId()).isEqualTo(BUYER_ID);
        assertThat(dto.toUserId()).isEqualTo(SELLER_ID);
        assertThat(dto.body()).isEqualTo(BODY);
        assertThat(dto.status()).isEqualTo(MessageStatus.SENT);
        assertThat(dto.sentAt()).isEqualTo(SENT_AT);
        assertThat(dto.inReplyToMessageId()).isNull();

        verify(messageRepository)
                .findParticipantMessages(LISTING_ID, BUYER_ID);

        verifyNoOtherThreadInteractions();
    }

    @Test
    @DisplayName("Should return an empty thread to a non-participant")
    void shouldReturnEmptyThreadToStranger() {

        // Arrange
        stubListingFor(STRANGER_ID);

        when(messageRepository
                .findParticipantMessages(LISTING_ID, STRANGER_ID))
                .thenReturn(List.of());

        // Act
        List<MessageThreadDto> result = service.readThread(LISTING_ID, STRANGER_ID);

        // Assert
        assertThat(result).isEmpty();

        verify(messageRepository)
                .findParticipantMessages(LISTING_ID, STRANGER_ID);

        verifyNoOtherThreadInteractions();
    }

    // ------------- Thread Retrieval Failure Tests -------------------

    @Test
    @DisplayName("Should reject conversation retrieval for an unknown listing")
    void shouldRejectUnknownListing() {

        // Arrange
        when(listingService.findById(LISTING_ID, BUYER_ID))
                .thenThrow(new ResourceNotFoundException(
                        "Listing not found"));

        // Act & Assert
        assertThrows(
                ResourceNotFoundException.class,
                () -> service.readThread(LISTING_ID, BUYER_ID));

        verifyNoInteractions(
                messageRepository,
                rabbitTemplate,
                recipientResolver);
    }

    // ------------- Test Fixtures -------------------

    private Listing createListing() {
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(SELLER_ID);

        return new Listing().withOwner(owner);
    }

    private MessageEntity createMessage(Long senderId, Long recipientId) {
        return new MessageEntity()
                .withMessageId(UUID.randomUUID())
                .withListingId(LISTING_ID)
                .withFromUserId(senderId)
                .withToUserId(recipientId)
                .withBody(BODY)
                .withStatus(MessageStatus.SENT)
                .withSentAt(SENT_AT);
    }

    // ------------- Stubbing Helpers -------------------

    private void stubRecipientResolution() {
        when(recipientResolver.resolve(LISTING_ID, BUYER_ID, null))
                .thenReturn(SELLER_ID);
    }

    private void stubListingFor(Long userId) {
        Listing listing = createListing();

        when(listingService.findById(LISTING_ID, userId))
                .thenReturn(listing);
    }

    // ------------- Verification Helpers -------------------

    private void verifyNoOtherThreadInteractions() {
        verifyNoMoreInteractions(messageRepository);
        verifyNoInteractions(rabbitTemplate, recipientResolver);
    }
}