package com.app.listings.application.service;

import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.domain.repository.ListingRepository;
import com.app.listings.domain.repository.UserRepository;
import com.app.listings.web.dto.ListingRequestDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Override
    public Listing findById(Long id, Long requestingUserId) {
        return listingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Listing with id " + id + " not found"));
    }

    @Override
    public void update(Long id, Long requestingUserId, Object dto) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void delete(Long id, Long requestingUserId) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
