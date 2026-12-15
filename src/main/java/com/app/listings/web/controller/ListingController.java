
package com.app.listings.web.controller;

import com.app.listings.application.service.ListingService;
import com.app.listings.application.service.UserService;
import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import com.app.listings.web.dto.ListingRequestDto;
import com.app.listings.web.dto.ListingResponseDto;
import com.app.listings.web.dto.ListingV2RequestDto;
import com.app.listings.web.dto.ListingV2ResponseDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Null;

import java.math.BigDecimal;
import java.net.URI;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.server.ResponseStatusException;

/**
 * REST controller for managing marketplace listings.
 *
 * Supports V1 and V2 API contracts, pagination, filtering,
 * ownership-based visibility and V2 distance search.
 *
 * Business rules are delegated to ListingService.
 */
@RestController
@RequestMapping("/listings")
public class ListingController {

    // ----------- Attributes ----------------

    private final ListingService listingService;
    private final UserService userService;

    // ------------- Constructor -------------------

    public ListingController(
            ListingService listingService,
            UserService userService) {

        this.listingService = listingService;
        this.userService = userService;
    }

    // ------------- Public Methods -------------------

    /**
     * Creates a listing for the authenticated seller.
     *
     * Resolves the owner from the authenticated identity rather
     * than trusting client-provided ownership information.
     *
     * @param request        the validated listing input
     * @param authentication the authenticated user identity
     * @return the created listing with HTTP 201 and a Location header
     */
    @PostMapping(version = "1")
    public ResponseEntity<ListingResponseDto> create(
            @Valid @RequestBody ListingRequestDto request,
            Authentication authentication) {

        String email = authentication.getName();

        Long ownerId = userService.findByEmail(email).getId();

        Listing listing = listingService.create(ownerId, request);

        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(listing.getId())
                .toUri();

        return ResponseEntity.created(location)
                .body(ListingResponseDto.from(listing));
    }

    /**
     * Creates a listing using the V2 API contract.
     *
     * @param request        the validated V2 listing input
     * @param authentication the authenticated user identity
     * @return the created V2 listing with HTTP 201 and a Location header
     */
    @PostMapping(version = "2")
    public ResponseEntity<ListingV2ResponseDto> createV2(
            @Valid @RequestBody ListingV2RequestDto request,
            Authentication authentication) {

        String email = authentication.getName();

        Long ownerId = userService.findByEmail(email).getId();

        Listing listing = listingService.createV2(ownerId, request);

        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(listing.getId())
                .toUri();

        return ResponseEntity.created(location)
                .body(ListingV2ResponseDto.from(listing, true));
    }

    /**
     * Returns a paginated collection of listings with optional filters.
     *
     * Distance search parameters are not supported in V1.
     *
     * @param category       the optional category filter
     * @param maxPrice       the inclusive maximum price
     * @param lat            unsupported latitude parameter in V1
     * @param lng            unsupported longitude parameter in V1
     * @param radius         unsupported search radius in V1
     * @param pageable       the pagination and sorting parameters
     * @param authentication the authenticated user identity
     * @return a page of public listing DTOs
     */
    @GetMapping(version = "1")
    public Page<ListingResponseDto> list(
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) BigDecimal maxPrice,
            @Null @RequestParam(required = false) Double lat,
            @Null @RequestParam(required = false) Double lng,
            @Null @RequestParam(required = false) Integer radius,
            @ParameterObject @PageableDefault(size = 20, sort = "id") Pageable pageable,
            Authentication authentication) {

        Long requestingUserId = authentication == null ? null
                : userService.findByEmail(authentication.getName()).getId();

        return listingService
                .list(category, maxPrice, requestingUserId, pageable)
                .map(ListingResponseDto::from);
    }

    /**
     * Returns visible V2 listings with optional distance filtering.
     *
     * Distance search requires latitude, longitude and radius.
     * Without these parameters, normal listing search is performed.
     *
     * @param category       the optional category filter
     * @param maxPrice       the inclusive maximum price
     * @param lat            the search latitude
     * @param lng            the search longitude
     * @param radius         the search radius in kilometers
     * @param pageable       the pagination and sorting parameters
     * @param authentication the authenticated user identity
     * @return a page of V2 listing DTOs
     * @throws MissingServletRequestParameterException if distance parameters are
     *                                                 incomplete
     * @throws ResponseStatusException                 if distance parameters are
     *                                                 invalid
     */
    @GetMapping(version = "2")
    public Page<ListingV2ResponseDto> listV2(
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Integer radius,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable,
            Authentication authentication)
            throws MissingServletRequestParameterException {

        Long requestingUserId = authentication == null ? null
                : userService.findByEmail(authentication.getName()).getId();

        if (lat != null || lng != null || radius != null) {

            if (lat == null) {
                throw new MissingServletRequestParameterException("lat", "Double");
            }

            if (lng == null) {
                throw new MissingServletRequestParameterException("lng", "Double");
            }

            if (radius == null) {
                throw new MissingServletRequestParameterException("radius", "Integer");
            }

            if (radius < 1 || lat < -90 || lat > 90
                    || lng < -180 || lng > 180) {

                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid distance search parameters");
            }
        }

        Page<Listing> listings;

        if (lat == null && lng == null && radius == null) {

            listings = listingService.list(
                    category,
                    maxPrice,
                    requestingUserId,
                    pageable);

        } else {

            listings = listingService.searchNearby(
                    category,
                    maxPrice,
                    requestingUserId,
                    lat,
                    lng,
                    radius,
                    pageable);
        }

        return listings.map(listing -> {

            boolean isOwner = requestingUserId != null
                    && requestingUserId.equals(listing.getOwner().getId());

            return ListingV2ResponseDto.from(listing, isOwner);
        });
    }

    /**
     * Returns a listing if it is visible to the requesting user.
     *
     * Anonymous callers are represented by a null user identifier.
     *
     * @param id             the listing identifier
     * @param authentication the authenticated user identity
     * @return the visible listing DTO
     */
    @GetMapping(path = "/{id}", version = "1")
    public ListingResponseDto get(
            @PathVariable Long id,
            Authentication authentication) {

        Long requestingUserId = authentication == null ? null
                : userService.findByEmail(authentication.getName()).getId();

        return ListingResponseDto.from(
                listingService.findById(id, requestingUserId));
    }

    /**
     * Returns a visible listing using the V2 API contract.
     *
     * Private fields are exposed only to the listing owner.
     *
     * @param id             the listing identifier
     * @param authentication the authenticated user identity
     * @return the visible V2 listing DTO
     */
    @GetMapping(path = "/{id}", version = "2")
    public ListingV2ResponseDto getV2(
            @PathVariable Long id,
            Authentication authentication) {

        Long requestingUserId = authentication == null ? null
                : userService.findByEmail(authentication.getName()).getId();

        Listing listing = listingService.findById(id, requestingUserId);

        boolean isOwner = requestingUserId != null
                && requestingUserId.equals(listing.getOwner().getId());

        return ListingV2ResponseDto.from(listing, isOwner);
    }

    /**
     * Updates an existing listing using the V1 API contract.
     *
     * @param id             the listing identifier
     * @param request        the validated listing input
     * @param authentication the authenticated user identity
     * @return the updated listing DTO
     */
    @PutMapping(path = "/{id}", version = "1")
    public ListingResponseDto update(
            @PathVariable Long id,
            @Valid @RequestBody ListingRequestDto request,
            Authentication authentication) {

        Long requestingUserId = userService
                .findByEmail(authentication.getName()).getId();

        Listing listing = listingService.update(
                id, requestingUserId, request);

        return ListingResponseDto.from(listing);
    }

    /**
     * Updates an existing listing using the V2 API contract.
     *
     * @param id             the listing identifier
     * @param request        the validated V2 listing input
     * @param authentication the authenticated user identity
     * @return the updated V2 listing DTO
     */
    @PutMapping(path = "/{id}", version = "2")
    public ListingV2ResponseDto updateV2(
            @PathVariable Long id,
            @Valid @RequestBody ListingV2RequestDto request,
            Authentication authentication) {

        String email = authentication.getName();

        Long requestingUserId = userService.findByEmail(email).getId();

        Listing listing = listingService.updateV2(
                id, requestingUserId, request);

        return ListingV2ResponseDto.from(listing, true);
    }

    /**
     * Deletes a listing owned by the authenticated user.
     *
     * @param id             the listing identifier
     * @param authentication the authenticated user identity
     */
    @DeleteMapping(path = "/{id}", version = "1")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable Long id,
            Authentication authentication) {

        Long requestingUserId = userService
                .findByEmail(authentication.getName()).getId();

        listingService.delete(id, requestingUserId);
    }

    /**
     * Deletes a listing using the V2 API contract.
     *
     * @param id             the listing identifier
     * @param authentication the authenticated user identity
     */
    @DeleteMapping(path = "/{id}", version = "2")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteV2(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication.getName();

        Long requestingUserId = userService.findByEmail(email).getId();

        listingService.delete(id, requestingUserId);
    }
}
