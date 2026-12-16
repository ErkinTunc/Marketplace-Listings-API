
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
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for message persistence and retrieval
 * using PostgreSQL, Hibernate and Spring Data JPA.
 *
 * Test transactions are rolled back to preserve existing data.
 */
@SpringBootTest
@Transactional
@DisplayName("Message Repository Integration Tests")
class MessageRepositoryTest {

    // --------------------- Dependencies -----------------

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private EntityManager entityManager;

    // --------------------- Persistence and Retrieval Tests -----------------

    /**
     * Verifies that a message can be persisted and retrieved
     * using both UUID and String representations of its business ID.
     *
     * Clears the persistence context to ensure that retrieval
     * uses the database rather than Hibernate's first-level cache.
     */
    @Test
    @DisplayName("Should persist and retrieve a message by its business ID")
    void shouldSaveAndFindMessageByMessageId() {

        // Arrange
        User buyer = createUser("buyer");
        User seller = createUser("seller");
        Listing listing = createListing(seller);

        UUID messageId = UUID.randomUUID();

        Instant sentAt = Instant.now()
                .truncatedTo(ChronoUnit.SECONDS);

        MessageEntity message = new MessageEntity()
                .withMessageId(messageId)
                .withListingId(listing.getId())
                .withFromUserId(buyer.getId())
                .withToUserId(seller.getId())
                .withBody("Is the laptop still available?")
                .withStatus(MessageStatus.SENT)
                .withSentAt(sentAt);

        // Act
        messageRepository.saveAndFlush(message);
        entityManager.clear();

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
        assertThat(found.getSentAt()).isEqualTo(sentAt);
        assertThat(found.getInReplyToMessageId()).isNull();

        entityManager.clear();

        assertThat(messageRepository
                .findByMessageId(messageId.toString()))
                .isPresent();
    }

    // --------------------- Test Fixtures -----------------

    /**
     * Persists a test user with a unique email address
     * to avoid conflicts with existing database records.
     *
     * @param username the username of the test user
     * @return the persisted user with its generated database ID
     */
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

    private Listing createListing(User owner) {
        return listingRepository.save(
                new Listing()
                        .withTitle("Test laptop")
                        .withPrice(new BigDecimal("500.00"))
                        .withCategory(Category.ELECTRONICS)
                        .withCreationDate(Instant.now())
                        .withOwner(owner));
    }
}
