package com.app.listings.messaging;

import com.app.listings.domain.Category;
import com.app.listings.domain.Role;
import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.entity.User;
import com.app.listings.domain.repository.ListingRepository;
import com.app.listings.domain.repository.UserRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for message persistence and retrieval.
 * Test transactions are rolled back to preserve existing data.
 */
@SpringBootTest
@Transactional
@DisplayName("Message Repository Integration Tests")
class MessageRepositoryTest {

    // ------------- Constants -------------------

    private static final Instant SENT_AT = Instant.parse("2026-01-01T10:00:00Z");

    // ------------- Dependencies -------------------

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private EntityManager entityManager;

    // ------------- Persistence Tests -------------------

    @Test
    @DisplayName("Should persist and retrieve a message by its business ID")
    void shouldSaveAndFindMessageByMessageId() {

        // Arrange
        User buyer = createUser("buyer");
        User seller = createUser("seller");
        Listing listing = createListing(seller);

        MessageEntity message = newMessage(
                listing, buyer, seller, SENT_AT)
                .withBody("Is the laptop still available?");

        UUID messageId = message.getMessageId();

        // Act
        messageRepository.save(message);
        flushAndClear();

        MessageEntity found = messageRepository
                .findByMessageId(messageId)
                .orElseThrow();

        // Assert
        assertThat(found.getId()).isNotNull();
        assertThat(found.getMessageId()).isEqualTo(messageId);
        assertThat(found.getListingId()).isEqualTo(listing.getId());
        assertThat(found.getFromUserId()).isEqualTo(buyer.getId());
        assertThat(found.getToUserId()).isEqualTo(seller.getId());
        assertThat(found.getBody()).isEqualTo(message.getBody());
        assertThat(found.getStatus()).isEqualTo(MessageStatus.SENT);
        assertThat(found.getSentAt()).isEqualTo(SENT_AT);
        assertThat(found.getInReplyToMessageId()).isNull();

        entityManager.clear();

        assertThat(messageRepository.findByMessageId(messageId.toString()))
                .isPresent();
    }

    // ------------- Listing Retrieval Tests -------------------

    @Test
    @DisplayName("Should retrieve all messages for a listing in chronological order")
    void shouldFindListingMessagesInOrder() {

        // Arrange
        User seller = createUser("seller");
        User buyer = createUser("buyer");
        User otherBuyer = createUser("other-buyer");

        Listing listing = createListing(seller);
        Listing otherListing = createListing(seller);

        MessageEntity latest = createMessage(
                listing, seller, buyer, SENT_AT.plusSeconds(60));

        MessageEntity first = createMessage(
                listing, buyer, seller, SENT_AT);

        MessageEntity second = createMessage(
                listing, otherBuyer, seller, SENT_AT);

        createMessage(
                otherListing, buyer, seller, SENT_AT);

        flushAndClear();

        // Act
        var messages = messageRepository
                .findByListingIdOrderBySentAtAscIdAsc(listing.getId());

        // Assert
        assertThat(messages)
                .extracting(MessageEntity::getMessageId)
                .containsExactly(
                        first.getMessageId(),
                        second.getMessageId(),
                        latest.getMessageId());
    }

    // ------------- Participant Retrieval Tests -------------------

    @Test
    @DisplayName("Should retrieve only messages involving the participant")
    void shouldFindOnlyParticipantMessages() {

        // Arrange
        User seller = createUser("seller");
        User buyer = createUser("buyer");
        User otherBuyer = createUser("other-buyer");

        Listing listing = createListing(seller);
        Listing otherListing = createListing(seller);

        MessageEntity incoming = createMessage(
                listing, seller, buyer, SENT_AT.plusSeconds(60));

        MessageEntity outgoing = createMessage(
                listing, buyer, seller, SENT_AT);

        createMessage(
                listing, otherBuyer, seller, SENT_AT);

        createMessage(
                otherListing, buyer, seller, SENT_AT);

        createMessage(
                otherListing, seller, buyer, SENT_AT);

        flushAndClear();

        // Act
        var messages = messageRepository.findParticipantMessages(
                listing.getId(), buyer.getId());

        // Assert
        assertThat(messages)
                .extracting(MessageEntity::getMessageId)
                .containsExactly(
                        outgoing.getMessageId(),
                        incoming.getMessageId());
    }

    @Test
    @DisplayName("Should return no messages for a non-participant")
    void shouldReturnEmptyListForNonParticipant() {

        // Arrange
        User seller = createUser("seller");
        User buyer = createUser("buyer");
        User stranger = createUser("stranger");

        Listing listing = createListing(seller);

        createMessage(listing, buyer, seller, SENT_AT);

        flushAndClear();

        // Act
        var messages = messageRepository.findParticipantMessages(
                listing.getId(), stranger.getId());

        // Assert
        assertThat(messages).isEmpty();
    }

    // --------------------- Status Management Tests -----------------

    @Test
    @DisplayName("Should mark only pending messages as sent")
    void shouldMarkOnlyPendingMessagesAsSent() {

        // Arrange
        User seller = createUser("seller");
        User buyer = createUser("buyer");
        Listing listing = createListing(seller);

        MessageEntity pending = messageRepository.save(
                newMessage(listing, buyer, seller, SENT_AT)
                        .withStatus(MessageStatus.PENDING));

        MessageEntity delivered = messageRepository.save(
                newMessage(listing, buyer, seller, SENT_AT)
                        .withStatus(MessageStatus.DELIVERED)
                        .withDeliveredAt(SENT_AT.plusSeconds(1)));

        flushAndClear();

        // Act
        int updated = messageRepository.markSentIfPending(
                pending.getMessageId());

        int repeated = messageRepository.markSentIfPending(
                pending.getMessageId());

        int ignored = messageRepository.markSentIfPending(
                delivered.getMessageId());

        entityManager.clear();

        // Assert
        assertThat(updated).isEqualTo(1);
        assertThat(repeated).isZero();
        assertThat(ignored).isZero();

        assertThat(messageRepository
                .findByMessageId(pending.getMessageId())
                .orElseThrow()
                .getStatus())
                .isEqualTo(MessageStatus.SENT);

        assertThat(messageRepository
                .findByMessageId(delivered.getMessageId())
                .orElseThrow()
                .getStatus())
                .isEqualTo(MessageStatus.DELIVERED);
    }

    @Test
    @DisplayName("Should revert sent messages and retrieve pending messages in order")
    void shouldRevertAndRetrievePendingMessages() {

        // Arrange
        User seller = createUser("seller");
        User buyer = createUser("buyer");
        Listing listing = createListing(seller);

        MessageEntity oldest = messageRepository.save(
                newMessage(listing, buyer, seller, SENT_AT)
                        .withStatus(MessageStatus.PENDING));

        MessageEntity sent = messageRepository.save(
                newMessage(listing, buyer, seller,
                        SENT_AT.plusSeconds(10)));

        MessageEntity delivered = messageRepository.save(
                newMessage(listing, buyer, seller,
                        SENT_AT.plusSeconds(20))
                        .withStatus(MessageStatus.DELIVERED)
                        .withDeliveredAt(SENT_AT.plusSeconds(21)));

        flushAndClear();

        // Act
        int reverted = messageRepository.revertToPendingIfSent(
                sent.getMessageId());

        int repeated = messageRepository.revertToPendingIfSent(
                sent.getMessageId());

        int ignored = messageRepository.revertToPendingIfSent(
                delivered.getMessageId());

        entityManager.clear();

        var pending = messageRepository
                .findByStatusOrderBySentAtAscIdAsc(
                        MessageStatus.PENDING);

        // Assert
        assertThat(reverted).isEqualTo(1);
        assertThat(repeated).isZero();
        assertThat(ignored).isZero();

        assertThat(pending)
                .extracting(MessageEntity::getMessageId)
                .containsSubsequence(
                        oldest.getMessageId(),
                        sent.getMessageId())
                .doesNotContain(delivered.getMessageId());

        assertThat(messageRepository
                .findByMessageId(delivered.getMessageId())
                .orElseThrow()
                .getStatus())
                .isEqualTo(MessageStatus.DELIVERED);
    }

    // ------------- User Fixtures -------------------

    private User createUser(String username) {
        return userRepository.save(
                new User()
                        .withEmail(username + "-" + UUID.randomUUID()
                                + "@example.com")
                        .withUsername(username)
                        .withPasswordHash("test-password-hash")
                        .withRole(Role.SELLER)
                        .withRegistrationDate(Instant.now()));
    }

    // ------------- Listing Fixtures -------------------

    private Listing createListing(User owner) {
        return listingRepository.save(
                new Listing()
                        .withTitle("Test laptop")
                        .withPrice(new BigDecimal("500.00"))
                        .withCategory(Category.ELECTRONICS)
                        .withCreationDate(Instant.now())
                        .withOwner(owner));
    }

    // ------------- Message Fixtures -------------------

    private MessageEntity newMessage(
            Listing listing,
            User sender,
            User recipient,
            Instant sentAt) {

        return new MessageEntity()
                .withMessageId(UUID.randomUUID())
                .withListingId(listing.getId())
                .withFromUserId(sender.getId())
                .withToUserId(recipient.getId())
                .withBody("Test message")
                .withStatus(MessageStatus.SENT)
                .withSentAt(sentAt);
    }

    private MessageEntity createMessage(
            Listing listing,
            User sender,
            User recipient,
            Instant sentAt) {

        return messageRepository.save(
                newMessage(listing, sender, recipient, sentAt));
    }

    // ------------- Persistence Helpers -------------------

    /**
     * Flushes pending changes and clears the persistence context
     * to ensure subsequent queries read from the database.
     */
    private void flushAndClear() {
        messageRepository.flush();
        entityManager.clear();
    }
}