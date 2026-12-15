package com.app.listings.application.service;

import com.app.listings.domain.entity.Listing;
import com.app.listings.web.dto.ListingRequestDto;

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

    Listing findById(Long id, Long requestingUserId);

    Listing update(Long id, Long requestingUserId, ListingRequestDto dto);

    void delete(Long id, Long requestingUserId);
}
