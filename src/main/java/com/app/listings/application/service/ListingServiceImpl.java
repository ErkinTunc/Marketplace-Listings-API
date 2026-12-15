package com.app.listings.application.service;

import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.domain.repository.ListingRepository;
import com.app.listings.domain.repository.UserRepository;
import com.app.listings.web.dto.ListingRequestDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.listings.domain.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.math.BigDecimal;

import com.app.listings.domain.entity.User;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * ListingService implementation.
 * To be completed according to exercise.md (Steps 2-3 - CRUD & security,
 * Step 6 - versioning, Step 7 - geolocation).
 */
@Service
public class ListingServiceImpl implements ListingService {

    // ----------- Attributes ----------------

    private final ListingRepository listingRepository;
    private final UserRepository userRepository;

    // ------------- Constructor -------------------

    public ListingServiceImpl(ListingRepository listingRepository, UserRepository userRepository) {
        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
    }

    // ------------- Public Methods -------------------

    /**
     * Creates and persists a listing within a single transaction.
     *
     * The creation timestamp is truncated to microseconds
     * to match PostgreSQL precision. New listings are always
     * active regardless of the requested active state.
     *
     * @param ownerId the identifier of the listing owner
     * @param dto     the validated listing input
     * @return the persisted listing
     * @throws ResourceNotFoundException if the owner does not exist
     */
    @Override
    @Transactional
    public Listing create(Long ownerId, ListingRequestDto dto) {

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + ownerId + " not found"));

        Listing listing = new Listing()
                .withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory())
                .withOwner(owner)
                .withCreationDate(Instant.now().truncatedTo(ChronoUnit.MICROS))
                .withActive(true);

        return listingRepository.save(listing);
    }

    /**
     * Retrieves matching listings using database-level filtering
     * and pagination without modifying persisted data.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<Listing> list(
            Category category,
            BigDecimal maxPrice,
            Pageable pageable) {

        return listingRepository.search(category, maxPrice, pageable);
    }

    @Override
    public Listing findById(Long id, Long requestingUserId) {
        return listingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Listing with id " + id + " not found"));
    }

    @Override
    @Transactional
    public Listing update(Long id, Long requestingUserId, ListingRequestDto dto) {

        Listing listing = findById(id, requestingUserId);

        listing.withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory());

        if (dto.getActive() != null) {
            listing.withActive(dto.getActive());
        }

        return listingRepository.save(listing);
    }

    @Override
    @Transactional
    public void delete(Long id, Long requestingUserId) {
        findById(id, requestingUserId);
        listingRepository.deleteById(id);
    }
}
