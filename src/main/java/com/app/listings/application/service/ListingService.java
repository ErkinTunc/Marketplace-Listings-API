package com.app.listings.application.service;

import java.math.BigDecimal;

import com.app.listings.domain.Category;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.app.listings.domain.entity.Listing;
import com.app.listings.web.dto.ListingRequestDto;
import com.app.listings.web.dto.ListingV2RequestDto;

/**
 * Listing service - application port.
 * Implement the business logic:
 * - CRUD (create, read, update, delete)
 * - visibility rules (private fields depending on role)
 * - activation / deactivation
 * - ownership check (403 if not owner)
 * - geolocation (Nominatim consumption with fallback)
 */
public interface ListingService {

    /**
     * Creates an active listing owned by the specified user.
     *
     * The creation date and initial active state are managed
     * by the server, not by the client.
     *
     * @param ownerId the identifier of the listing owner
     * @param dto     the validated listing input
     * @return the persisted listing
     */
    Listing create(Long ownerId, ListingRequestDto dto);

    /**
    * Creates a listing using the V2 request contract.
    */
    Listing createV2(Long ownerId, ListingV2RequestDto dto);

    /**
     * Returns a page of listings visible to the requesting user.
     *
     * @param category         the optional category filter
     * @param maxPrice         the inclusive maximum price
     * @param requestingUserId the caller ID, or null for anonymous users
     * @param pageable         the pagination parameters
     * @return a page of visible listings
     */
    Page<Listing> list(Category category, BigDecimal maxPrice, Long requestingUserId, Pageable pageable);

    Page<Listing> searchNearby(Category category, BigDecimal maxPrice, Long requestingUserId, double latitude, double longitude, int radius, Pageable pageable);
    
    Listing findById(Long id, Long requestingUserId);

    Listing update(Long id, Long requestingUserId, ListingRequestDto dto);

    /**
     * Updates a listing using the V2 request contract.
    */
    Listing updateV2(Long id, Long requestingUserId, ListingV2RequestDto dto);
    
    void delete(Long id, Long requestingUserId);
}
