package com.app.listings.application.service;

import com.app.listings.application.port.GeocodingPort;
import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.entity.User;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.domain.repository.ListingRepository;
import com.app.listings.domain.repository.UserRepository;
import com.app.listings.web.dto.ListingRequestDto;
import com.app.listings.web.dto.ListingV2RequestDto;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;

/**
 * Manages listing creation, search, updates and deletion.
 * Enforces ownership and visibility rules and supports V2 geocoding and
 * distance search.
 */
@Service
public class ListingServiceImpl implements ListingService {

    // ----------- Constants ----------------

    private static final Logger LOGGER = LoggerFactory.getLogger(ListingServiceImpl.class);
    private static final double EARTH_RADIUS_KM = 6371.0;

    // ----------- Attributes ----------------

    private final ListingRepository listingRepository;
    private final UserRepository userRepository;
    private final GeocodingPort geocodingPort;
    private final Counter creationCounter;

    // ------------- Constructor -------------------

    public ListingServiceImpl(
            ListingRepository listingRepository,
            UserRepository userRepository,
            MeterRegistry meterRegistry,
            GeocodingPort geocodingPort) {

        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
        this.geocodingPort = geocodingPort;
        this.creationCounter = Counter.builder("listings.creations")
                .description("Number of successful listing creations")
                .register(meterRegistry);
    }

    // ------------- Public Methods -------------------

    /**
     * Creates and persists a listing, then increments the creation counter.
     *
     * @param ownerId the identifier of the listing owner
     * @param dto     the validated listing input
     * @return the persisted listing
     * @throws ResourceNotFoundException if the owner does not exist
     */
    @Override
    @Transactional
    public Listing create(Long ownerId, ListingRequestDto dto) {
        Listing listing = newListingForOwner(ownerId)
                .withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory());

        return saveCreatedListing(listing);
    }

    /**
     * Creates a V2 listing and enriches its geographical coordinates
     * when a street address is provided.
     *
     * @param ownerId the identifier of the listing owner
     * @param dto     the validated V2 listing input
     * @return the persisted listing
     * @throws ResourceNotFoundException if the owner does not exist
     */
    @Override
    @Transactional
    public Listing createV2(Long ownerId, ListingV2RequestDto dto) {
        Listing listing = newListingForOwner(ownerId)
                .withTitle(dto.getTitle())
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

        enrichCoordinates(listing, dto.getStreetAddress());

        return saveCreatedListing(listing);
    }

    /**
     * Applies visibility rules at database level before pagination.
     *
     * @param category         the optional category filter
     * @param maxPrice         the optional maximum price
     * @param requestingUserId the caller's identifier, or null for anonymous
     *                         callers
     * @param pageable         the pagination and sorting parameters
     * @return a page of visible listings
     */
    @Override
    @Transactional(readOnly = true)
    public Page<Listing> list(
            Category category,
            BigDecimal maxPrice,
            Long requestingUserId,
            Pageable pageable) {

        return listingRepository.search(category, maxPrice, requestingUserId, pageable);
    }

    /**
     * Finds visible listings within the requested radius, sorted by distance.
     * Distance filtering is performed before pagination.
     *
     * @param category         the optional category filter
     * @param maxPrice         the optional maximum price
     * @param requestingUserId the caller's identifier, or null for anonymous
     *                         callers
     * @param latitude         the search latitude
     * @param longitude        the search longitude
     * @param radius           the search radius in kilometers
     * @param pageable         the pagination parameters
     * @return a page of nearby listings, closest first
     */
    @Override
    @Transactional(readOnly = true)
    public Page<Listing> searchNearby(
            Category category,
            BigDecimal maxPrice,
            Long requestingUserId,
            double latitude,
            double longitude,
            int radius,
            Pageable pageable) {

        List<Listing> visibleListings = listingRepository.search(
                category, maxPrice, requestingUserId, Pageable.unpaged()).getContent();

        List<Listing> nearbyListings = new ArrayList<>();

        for (Listing listing : visibleListings) {
            if (listing.getLatitude() == null || listing.getLongitude() == null) {
                continue;
            }

            double distanceKm = distanceFrom(listing, latitude, longitude);

            if (distanceKm <= radius) {
                nearbyListings.add(listing);
            }
        }

        nearbyListings.sort(Comparator.comparingDouble(
                listing -> distanceFrom(listing, latitude, longitude)));

        return paginate(nearbyListings, pageable);
    }

    /**
     * Retrieves a listing visible to the requesting user.
     * Hidden listings are treated as nonexistent for non-owners
     * to avoid disclosing their existence.
     *
     * @param id               the listing identifier
     * @param requestingUserId the caller's identifier, or null for anonymous
     *                         callers
     * @return the visible listing
     * @throws ResourceNotFoundException if the listing is missing or hidden from
     *                                   the caller
     */
    @Override
    @Transactional(readOnly = true)
    public Listing findById(Long id, Long requestingUserId) {
        Listing listing = listingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Listing with id " + id + " not found"));

        if (!listing.isActive() && !isOwner(listing, requestingUserId)) {
            throw new ResourceNotFoundException("Listing with id " + id + " not found");
        }

        return listing;
    }

    /**
     * Updates a visible listing only when the caller owns it.
     * An omitted active value preserves the existing state.
     *
     * @param id               the listing identifier
     * @param requestingUserId the authenticated user's identifier
     * @param dto              the validated listing input
     * @return the updated listing
     * @throws AccessDeniedException     if the visible listing belongs to another
     *                                   user
     * @throws ResourceNotFoundException if the listing is missing or hidden from
     *                                   the caller
     */
    @Override
    @Transactional
    public Listing update(Long id, Long requestingUserId, ListingRequestDto dto) {
        Listing listing = findOwnedListing(id, requestingUserId, "update");

        listing.withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory());

        if (dto.getActive() != null) {
            listing.withActive(dto.getActive());
        }

        return listingRepository.save(listing);
    }

    /**
     * Updates an existing V2 listing while preserving omitted V2-specific fields.
     * Resolves geographical coordinates when a nonblank street address is provided.
     *
     * @param id               the listing identifier
     * @param requestingUserId the authenticated user's identifier
     * @param dto              the validated V2 request
     * @return the updated listing
     * @throws AccessDeniedException     if the visible listing belongs to another
     *                                   user
     * @throws ResourceNotFoundException if the listing is missing or hidden from
     *                                   the caller
     */
    @Override
    @Transactional
    public Listing updateV2(Long id, Long requestingUserId, ListingV2RequestDto dto) {
        Listing listing = findOwnedListing(id, requestingUserId, "update");

        applyV2Updates(listing, dto);
        enrichCoordinates(listing, dto.getStreetAddress());

        return listingRepository.save(listing);
    }

    /**
     * Deletes a visible listing only when the caller owns it.
     *
     * @param id               the listing identifier
     * @param requestingUserId the authenticated user's identifier
     * @throws AccessDeniedException     if the visible listing belongs to another
     *                                   user
     * @throws ResourceNotFoundException if the listing is missing or hidden from
     *                                   the caller
     */
    @Override
    @Transactional
    public void delete(Long id, Long requestingUserId) {
        Listing listing = findOwnedListing(id, requestingUserId, "delete");
        listingRepository.delete(listing);
    }

    // ------------- Private Methods: Creation -------------------

    /**
     * Initializes a new active listing with its owner and creation date.
     *
     * @param ownerId the identifier of the listing owner
     * @return the initialized, unsaved listing
     * @throws ResourceNotFoundException if the owner does not exist
     */
    private Listing newListingForOwner(Long ownerId) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User with id " + ownerId + " not found"));

        return new Listing()
                .withOwner(owner)
                .withCreationDate(Instant.now().truncatedTo(ChronoUnit.MICROS))
                .withActive(true);
    }

    /**
     * Saves a newly created listing and increments the counter after save returns.
     *
     * @param listing the new listing
     * @return the persisted listing
     */
    private Listing saveCreatedListing(Listing listing) {
        Listing savedListing = listingRepository.save(listing);
        creationCounter.increment();
        return savedListing;
    }

    // ------------- Private Methods: Authorization -------------------

    /**
     * Checks ownership using the authenticated user's identifier.
     * Anonymous callers cannot own a listing.
     *
     * @param listing          the listing to check
     * @param requestingUserId the caller's identifier
     * @return true if the caller owns the listing
     */
    private boolean isOwner(Listing listing, Long requestingUserId) {
        return requestingUserId != null
                && requestingUserId.equals(listing.getOwner().getId());
    }

    /**
     * Loads a visible listing and verifies ownership before a write operation.
     *
     * @param id               the listing identifier
     * @param requestingUserId the authenticated user's identifier
     * @param action           the requested operation, used in the error message
     * @return the owned listing
     * @throws ResourceNotFoundException if the listing is missing or hidden from
     *                                   the caller
     * @throws AccessDeniedException     if the visible listing belongs to another
     *                                   user
     */
    private Listing findOwnedListing(Long id, Long requestingUserId, String action) {
        Listing listing = findById(id, requestingUserId);

        if (!isOwner(listing, requestingUserId)) {
            throw new AccessDeniedException("Only the owner can " + action + " this listing");
        }

        return listing;
    }

    // ------------- Private Methods: V2 Mapping -------------------

    /**
     * Updates base listing fields and preserves omitted V2-specific fields.
     *
     * @param listing the listing to update
     * @param dto     the validated V2 request
     */
    private void applyV2Updates(Listing listing, ListingV2RequestDto dto) {

        listing.withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(dto.getPrice())
                .withCategory(dto.getCategory());

        applyOptionalV2Fields(listing, dto);
    }

    // ------------- Private Methods: Geocoding -------------------

    /**
     * Enriches a listing with GPS coordinates when a street address
     * is provided in the current request.
     * Geocoding failures do not prevent the listing from being saved.
     *
     * @param listing       the listing to enrich
     * @param streetAddress the street address from the request
     */
    private void enrichCoordinates(Listing listing, String streetAddress) {
        if (!StringUtils.hasText(streetAddress)) {
            return;
        }

        String address = buildGeocodingAddress(listing, streetAddress);

        try {
            Optional<GeocodingPort.Coordinates> result = geocodingPort.geocode(address);

            if (result.isPresent()) {
                GeocodingPort.Coordinates coordinates = result.get();
                listing.withLatitude(coordinates.latitude())
                        .withLongitude(coordinates.longitude());
                return;
            }

            LOGGER.warn("Geocoding failed for {}: no result", address);
        } catch (RestClientException exception) {
            LOGGER.warn("Geocoding failed for {}: {}", address, exception.getMessage());
        }

        listing.withLatitude(null).withLongitude(null);
    }

    /**
     * Builds the address from the requested street and available city and country.
     *
     * @param listing       the listing containing the city and country
     * @param streetAddress the nonblank street address from the request
     * @return the formatted address sent to the geocoder
     */
    private String buildGeocodingAddress(Listing listing, String streetAddress) {
        StringJoiner addressParts = new StringJoiner(", ");
        addressParts.add(streetAddress.trim());

        if (StringUtils.hasText(listing.getCity())) {
            addressParts.add(listing.getCity().trim());
        }
        if (StringUtils.hasText(listing.getCountry())) {
            addressParts.add(listing.getCountry().trim());
        }

        return addressParts.toString();
    }

    // ------------- Private Methods: Distance Search -------------------

    /**
     * Computes the distance from the search point to a listing with coordinates.
     *
     * @param listing   the listing with non-null coordinates
     * @param latitude  the search latitude
     * @param longitude the search longitude
     * @return the distance in kilometers
     */
    private double distanceFrom(Listing listing, double latitude, double longitude) {
        return calculateDistance(latitude, longitude, listing.getLatitude(), listing.getLongitude());
    }

    /**
     * Calculates the great-circle distance using the Haversine formula.
     *
     * @param latitude1  the first latitude in degrees
     * @param longitude1 the first longitude in degrees
     * @param latitude2  the second latitude in degrees
     * @param longitude2 the second longitude in degrees
     * @return the distance in kilometers
     */
    private double calculateDistance(
            double latitude1, double longitude1, double latitude2, double longitude2) {

        double latitudeDelta = Math.toRadians(latitude2 - latitude1);
        double longitudeDelta = Math.toRadians(longitude2 - longitude1);

        double a = Math.sin(latitudeDelta / 2) * Math.sin(latitudeDelta / 2)
                + Math.cos(Math.toRadians(latitude1)) * Math.cos(Math.toRadians(latitude2))
                        * Math.sin(longitudeDelta / 2) * Math.sin(longitudeDelta / 2);

        double centralAngle = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * centralAngle;
    }

    /**
     * Paginates an already filtered and sorted list in memory.
     *
     * @param listings the filtered and sorted listings
     * @param pageable the requested pagination
     * @return the requested page with the total number of matching listings
     */
    private Page<Listing> paginate(List<Listing> listings, Pageable pageable) {
        if (pageable.isUnpaged()) {
            return new PageImpl<>(listings);
        }

        int start = (int) Math.min(pageable.getOffset(), listings.size());
        int end = Math.min(start + pageable.getPageSize(), listings.size());

        return new PageImpl<>(listings.subList(start, end), pageable, listings.size());
    }

    /**
     * Updates optional V2 fields only when a non-null value is provided.
     * Omitted fields retain their existing values.
     *
     * @param listing the listing to update
     * @param dto     the V2 request containing optional fields
     */
    private void applyOptionalV2Fields(Listing listing, ListingV2RequestDto dto) {

        if (dto.getNegotiable() != null) {
            listing.withNegotiable(dto.getNegotiable());
        }

        if (dto.getStreetAddress() != null) {
            listing.withStreetAddress(dto.getStreetAddress());
        }

        if (dto.getCity() != null) {
            listing.withCity(dto.getCity());
        }

        if (dto.getPostalCode() != null) {
            listing.withPostalCode(dto.getPostalCode());
        }

        if (dto.getCountry() != null) {
            listing.withCountry(dto.getCountry());
        }

        if (dto.getLatitude() != null) {
            listing.withLatitude(dto.getLatitude());
        }

        if (dto.getLongitude() != null) {
            listing.withLongitude(dto.getLongitude());
        }
    }
}
