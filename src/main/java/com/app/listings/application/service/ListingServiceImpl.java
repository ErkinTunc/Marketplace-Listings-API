package com.app.listings.application.service;

import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.domain.repository.ListingRepository;
import com.app.listings.domain.repository.UserRepository;
import com.app.listings.web.dto.ListingRequestDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import com.app.listings.domain.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.math.BigDecimal;

import com.app.listings.domain.entity.User;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.app.listings.web.dto.ListingV2RequestDto;

import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.PageImpl;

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
    private final Counter creationCounter;

    // ------------- Constructor -------------------

    public ListingServiceImpl(
            ListingRepository listingRepository,
            UserRepository userRepository,
            MeterRegistry meterRegistry) {

        this.listingRepository = listingRepository;
        this.userRepository = userRepository;

        this.creationCounter = Counter.builder("listings.creations")
                .description("Number of successful listing creations")
                .register(meterRegistry);
    }

    // ------------- Public Methods -------------------

    /**
     * Creates and persists a listing, then increments
     * the listing creation counter after the save succeeds.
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
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User with id " + ownerId + " not found"));

        Listing listing = new Listing()
                .withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory())
                .withOwner(owner)
                .withCreationDate(Instant.now().truncatedTo(ChronoUnit.MICROS))
                .withActive(true);

        Listing savedListing = listingRepository.save(listing);

        creationCounter.increment();

        return savedListing;
    }

    @Override
    @Transactional
    public Listing createV2(Long ownerId, ListingV2RequestDto dto) {

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User with id " + ownerId + " not found"));

        Listing listing = new Listing()
                .withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory())
                .withOwner(owner)
                .withCreationDate(Instant.now().truncatedTo(ChronoUnit.MICROS))
                .withActive(true)
                .withNegotiable(dto.getNegotiable())
                .withStreetAddress(dto.getStreetAddress())
                .withCity(dto.getCity())
                .withPostalCode(dto.getPostalCode())
                .withCountry(dto.getCountry())
                .withLatitude(dto.getLatitude())
                .withLongitude(dto.getLongitude());

        Listing savedListing = listingRepository.save(listing);

        creationCounter.increment();

        return savedListing;
    }

    /**
     * Applies visibility rules at database level before pagination.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<Listing> list(
            Category category,
            BigDecimal maxPrice,
            Long requestingUserId,
            Pageable pageable) {

        return listingRepository.search(
                category,
                maxPrice,
                requestingUserId,
                pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Listing> searchNearby(Category category, BigDecimal maxPrice, Long requestingUserId, double latitude, double longitude, int radius, Pageable pageable) {

        List<Listing> listings = listingRepository.search(
                category, maxPrice, requestingUserId, Pageable.unpaged()
        ).getContent();

        List<Listing> nearbyListings = new ArrayList<>();

        for (Listing listing : listings) {
            if (listing.getLatitude() == null || listing.getLongitude() == null) {
                continue;
            }

            double distance = calculateDistance(
                    latitude, longitude,
                   listing.getLatitude(), listing.getLongitude()
            );

            if (distance <= radius) {
                nearbyListings.add(listing);
            }
        }

        nearbyListings.sort((first, second) ->
                Double.compare(
                        calculateDistance(latitude, longitude, first.getLatitude(), first.getLongitude()),
                        calculateDistance(latitude, longitude, second.getLatitude(), second.getLongitude())
                )
        );

        if (pageable.isUnpaged()) {
            return new PageImpl<>(nearbyListings);
        }

        int start = (int) Math.min(pageable.getOffset(), nearbyListings.size());
        int end = Math.min(start + pageable.getPageSize(), nearbyListings.size());

        return new PageImpl<>(nearbyListings.subList(start, end), pageable, nearbyListings.size());
    }

    /**
     * Retrieves a listing visible to the requesting user.
     *
     * Hidden listings are treated as nonexistent for non-owners
     * to avoid disclosing their existence.
     */
    @Override
    @Transactional(readOnly = true)
    public Listing findById(Long id, Long requestingUserId) {

        Listing listing = listingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Listing with id " + id + " not found"));

        if (!listing.isActive() && !isOwner(listing, requestingUserId)) {
            throw new ResourceNotFoundException(
                    "Listing with id " + id + " not found");
        }

        return listing;
    }

    /**
     * Updates a visible listing only when the caller owns it.
     * An omitted active value preserves the existing state.
     */
    @Override
    @Transactional
    public Listing update(
            Long id,
            Long requestingUserId,
            ListingRequestDto dto) {

        Listing listing = findById(id, requestingUserId);

        if (!isOwner(listing, requestingUserId)) {
            throw new AccessDeniedException("Only the owner can update this listing");
        }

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
    public Listing updateV2(
            Long id,
            Long requestingUserId,
            ListingV2RequestDto dto) {

        Listing listing = findById(id, requestingUserId);

        if (!isOwner(listing, requestingUserId)) {
            throw new AccessDeniedException("Only the owner can update this listing");
        }

        listing.withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory())
                .withNegotiable(dto.getNegotiable())
                .withStreetAddress(dto.getStreetAddress())
                .withCity(dto.getCity())
                .withPostalCode(dto.getPostalCode())
                .withCountry(dto.getCountry())
                .withLatitude(dto.getLatitude())
                .withLongitude(dto.getLongitude());

        return listingRepository.save(listing);
    }

    /**
     * Deletes a visible listing only when the caller owns it.
     */
    @Override
    @Transactional
    public void delete(Long id, Long requestingUserId) {

        Listing listing = findById(id, requestingUserId);

        if (!isOwner(listing, requestingUserId)) {
            throw new AccessDeniedException(
                    "Only the owner can delete this listing");
        }

        listingRepository.delete(listing);
    }

    // ------------- Private Methods -------------------

    /**
     * Checks ownership using the authenticated user's identifier.
     * Anonymous callers cannot own a listing.
     */
    private boolean isOwner(Listing listing, Long requestingUserId) {
        return requestingUserId != null
                && requestingUserId.equals(listing.getOwner().getId());
    }

    private double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        double earthRadius = 6371.0;

        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return earthRadius * c;
    }
}
