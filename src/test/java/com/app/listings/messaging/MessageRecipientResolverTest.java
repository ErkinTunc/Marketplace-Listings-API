
package com.app.listings.messaging;

import com.app.listings.application.service.ListingService;
import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.entity.User;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.messaging.exception.InvalidMessageException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * Unit tests for recipient resolution and conversation
 * business rules without database or broker access.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Message Recipient Resolver Unit Tests")
class MessageRecipientResolverTest {

    // --------------------- Constants -----------------

    private static final Long LISTING_ID = 1L;
    private static final Long OTHER_LISTING_ID = 99L;

    private static final Long OWNER_ID = 1L;
    private static final Long BUYER_ID = 2L;
    private static final Long STRANGER_ID = 3L;

    private static final UUID MESSAGE_ID = UUID.fromString(
            "550e8400-e29b-41d4-a716-446655440000");

    // --------------------- Dependencies -----------------

    @Mock
    private ListingService listingService;

    @Mock
    private MessageRepository messageRepository;

    @InjectMocks
    private MessageRecipientResolver resolver;

    // --------------------- Recipient Resolution Tests -----------------

    @Test
    @DisplayName("Should resolve listing owner for an opening message")
    void shouldResolveOwnerForOpeningMessage() {

        // Arrange
        stubOpeningListing(BUYER_ID);

        // Act
        Long recipient = resolver.resolve(
                LISTING_ID, BUYER_ID, null);

        // Assert
        assertThat(recipient).isEqualTo(OWNER_ID);
        verifyNoInteractions(messageRepository);
    }

    @Test
    @DisplayName("Should resolve previous sender for a reply")
    void shouldResolvePreviousSenderForReply() {

        // Arrange
        stubVisibleListing(OWNER_ID);
        stubPreviousMessage(LISTING_ID);

        // Act
        Long recipient = resolver.resolve(
                LISTING_ID, OWNER_ID, MESSAGE_ID.toString());

        // Assert
        assertThat(recipient).isEqualTo(BUYER_ID);
    }

    // --------------------- Listing Validation Tests -----------------

    @Test
    @DisplayName("Should reject a missing or inaccessible listing")
    void shouldRejectMissingListing() {

        // Arrange
        when(listingService.findById(LISTING_ID, BUYER_ID))
                .thenThrow(new ResourceNotFoundException(
                        "Listing not found"));

        // Act & Assert
        assertThrows(
                ResourceNotFoundException.class,
                () -> resolver.resolve(
                        LISTING_ID, BUYER_ID, null));

        verifyNoInteractions(messageRepository);
    }

    // --------------------- Reply Validation Tests -----------------

    @Test
    @DisplayName("Should reject an invalid reply UUID")
    void shouldRejectInvalidReplyId() {

        // Arrange
        stubVisibleListing(OWNER_ID);

        // Act
        InvalidMessageException exception = assertThrows(
                InvalidMessageException.class,
                () -> resolver.resolve(
                        LISTING_ID, OWNER_ID, "invalid-uuid"));

        // Assert
        assertThat(exception.getFields())
                .containsKey("inReplyTo");

        verifyNoInteractions(messageRepository);
    }

    @Test
    @DisplayName("Should reject an unknown referenced message")
    void shouldRejectUnknownReply() {

        // Arrange
        stubVisibleListing(OWNER_ID);

        when(messageRepository.findByMessageId(MESSAGE_ID))
                .thenReturn(Optional.empty());

        // Act
        InvalidMessageException exception = assertThrows(
                InvalidMessageException.class,
                () -> resolver.resolve(
                        LISTING_ID, OWNER_ID,
                        MESSAGE_ID.toString()));

        // Assert
        assertThat(exception.getFields())
                .containsKey("inReplyTo");
    }

    @Test
    @DisplayName("Should reject a reply from another listing")
    void shouldRejectForeignListingReply() {

        // Arrange
        stubVisibleListing(OWNER_ID);
        stubPreviousMessage(OTHER_LISTING_ID);

        // Act
        InvalidMessageException exception = assertThrows(
                InvalidMessageException.class,
                () -> resolver.resolve(
                        LISTING_ID, OWNER_ID,
                        MESSAGE_ID.toString()));

        // Assert
        assertThat(exception.getFields())
                .containsKey("inReplyTo");
    }

    // --------------------- Conversation Authorization Tests -----------------

    @Test
    @DisplayName("Should reject a reply from a non-participant")
    void shouldRejectNonParticipantReply() {

        // Arrange
        stubVisibleListing(STRANGER_ID);
        stubPreviousMessage(LISTING_ID);

        // Act
        InvalidMessageException exception = assertThrows(
                InvalidMessageException.class,
                () -> resolver.resolve(
                        LISTING_ID, STRANGER_ID,
                        MESSAGE_ID.toString()));

        // Assert
        assertThat(exception.getFields())
                .containsKey("inReplyTo");
    }

    // --------------------- Self-Message Validation Tests -----------------

    @Test
    @DisplayName("Should reject an owner opening a conversation with themselves")
    void shouldRejectSelfOpeningMessage() {

        // Arrange
        stubOpeningListing(OWNER_ID);

        // Act
        InvalidMessageException exception = assertThrows(
                InvalidMessageException.class,
                () -> resolver.resolve(
                        LISTING_ID, OWNER_ID, null));

        // Assert
        assertThat(exception.getFields())
                .containsKey("toUserId");
    }

    @Test
    @DisplayName("Should reject a sender replying to their own message")
    void shouldRejectSelfReply() {

        // Arrange
        stubVisibleListing(BUYER_ID);
        stubPreviousMessage(LISTING_ID);

        // Act
        InvalidMessageException exception = assertThrows(
                InvalidMessageException.class,
                () -> resolver.resolve(
                        LISTING_ID, BUYER_ID,
                        MESSAGE_ID.toString()));

        // Assert
        assertThat(exception.getFields())
                .containsKey("toUserId");
    }

    // --------------------- Test Fixtures -----------------

    private void stubVisibleListing(Long callerId) {
        Listing listing = new Listing()
                .withOwner(mock(User.class));

        when(listingService.findById(LISTING_ID, callerId))
                .thenReturn(listing);
    }

    /**
     * Configures a visible listing with a known owner ID
     * for tests that exercise opening-message resolution.
     *
     * @param callerId the authenticated caller identifier
     */
    private void stubOpeningListing(Long callerId) {
        User owner = mock(User.class);
        when(owner.getId()).thenReturn(OWNER_ID);

        Listing listing = new Listing().withOwner(owner);

        when(listingService.findById(LISTING_ID, callerId))
                .thenReturn(listing);
    }

    /**
     * Configures an existing message sent by the buyer
     * to the listing owner.
     *
     * @param listingId the listing associated with the message
     */
    private void stubPreviousMessage(Long listingId) {
        MessageEntity previousMessage = new MessageEntity()
                .withMessageId(MESSAGE_ID)
                .withListingId(listingId)
                .withFromUserId(BUYER_ID)
                .withToUserId(OWNER_ID);

        when(messageRepository.findByMessageId(MESSAGE_ID))
                .thenReturn(Optional.of(previousMessage));
    }
}
