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
import java.math.BigDecimal;
import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.bind.MissingServletRequestParameterException;
import jakarta.validation.constraints.Null;
import org.springframework.web.server.ResponseStatusException;

/**
 * LISTINGS controller - base version (before versioning).
 *
 * <p>To do (exercise.md): - Step 2: wire the five endpoints, pagination (Page) + filters (category,
 * maxPrice), 201 + Location, 204 on delete - Step 3: anonymous reads (caller = null); owner-only
 * and hidden-listing rules are enforced in the service - Step 6: declare each endpoint for version
 * "1" and "2" (query parameter ?version=V1|V2, configured in ApiVersioningConfig), V2 visibility -
 * Step 9 (bonus): distance search on the V2 list
 *
 * <p>The response DTO illustrates the domain/DTO separation.
 */
@RestController
@RequestMapping("/listings")
public class ListingController {

  // ----------- Attributes ----------------

  private final ListingService listingService;
  private final UserService userService;

  // ------------- Constructor -------------------

  public ListingController(ListingService listingService, UserService userService) {
    this.listingService = listingService;
    this.userService = userService;
  }

  // ------------- Public Methods -------------------

  /**
   * Creates a listing for the authenticated seller.
   *
   * <p>Resolves the owner from the authenticated identity rather than trusting client-provided
   * ownership information.
   *
   * @param request the validated listing input
   * @param authentication the authenticated user identity
   * @return the created listing with HTTP 201 and a Location header
   */
  @PostMapping(version = "1")
  public ResponseEntity<ListingResponseDto> create(
      @Valid @RequestBody ListingRequestDto request, Authentication authentication) {

    String email = authentication.getName();

    Long ownerId = userService.findByEmail(email).getId();

    Listing listing = listingService.create(ownerId, request);

    URI location =
        ServletUriComponentsBuilder.fromCurrentRequestUri()
            .path("/{id}")
            .buildAndExpand(listing.getId())
            .toUri();

    return ResponseEntity.created(location).body(ListingResponseDto.from(listing));
  }

  @PostMapping(version = "2")
  public ResponseEntity<ListingV2ResponseDto> createV2(
      @Valid @RequestBody ListingV2RequestDto request, Authentication authentication) {

    String email = authentication.getName();
    Long ownerId = userService.findByEmail(email).getId();

    Listing listing = listingService.createV2(ownerId, request);

    URI location =
        ServletUriComponentsBuilder.fromCurrentRequestUri()
            .path("/{id}")
            .buildAndExpand(listing.getId())
            .toUri();

    return ResponseEntity.created(location).body(ListingV2ResponseDto.from(listing, true));
  }

  /**
   * Returns a paginated collection of listings with optional filters.
   *
   * @param category the optional category filter
   * @param maxPrice the inclusive maximum price
   * @param pageable the pagination and sorting parameters
   * @return a page of public listing DTOs
   */
  @GetMapping(version = "1")
  public Page<ListingResponseDto> list(
        @RequestParam(required = false) Category category,
        @RequestParam(required = false) BigDecimal maxPrice,
        @Null @RequestParam(required = false) Double lat,
        @Null @RequestParam(required = false) Double lng,
        @Null @RequestParam(required = false) Integer radius,
        @PageableDefault(size = 20, sort = "id") Pageable pageable,
        Authentication authentication) {

    Long requestingUserId =
        authentication == null ? null : userService.findByEmail(authentication.getName()).getId();

    return listingService
        .list(category, maxPrice, requestingUserId, pageable)
        .map(ListingResponseDto::from);
  }

    @GetMapping(version = "2")
    public Page<ListingV2ResponseDto> listV2(
          @RequestParam(required = false) Category category,
          @RequestParam(required = false) BigDecimal maxPrice,
          @RequestParam(required = false) Double lat,
          @RequestParam(required = false) Double lng,
          @RequestParam(required = false) Integer radius,
          @PageableDefault(size = 20) Pageable pageable,
          Authentication authentication) throws MissingServletRequestParameterException {

    Long requestingUserId =
        authentication == null ? null : userService.findByEmail(authentication.getName()).getId();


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

        if (radius < 1 || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid distance search parameters");
        }
    }

    Page<Listing> listings;

    if (lat == null && lng == null && radius == null) {
        listings = listingService.list(category, maxPrice, requestingUserId, pageable);
    } else {
        listings = listingService.searchNearby(category, maxPrice, requestingUserId, lat, lng, radius, pageable);
    }

    return listings.map(listing -> {
        boolean isOwner = requestingUserId != null
                && requestingUserId.equals(listing.getOwner().getId());

        return ListingV2ResponseDto.from(listing, isOwner);
    });
  }

  /**
   * Returns a listing if it is visible to the requesting user. Anonymous callers are represented by
   * a null user identifier.
   */
  @GetMapping(path = "/{id}", version = "1")
  public ListingResponseDto get(@PathVariable Long id, Authentication authentication) {

    Long requestingUserId =
        authentication == null ? null : userService.findByEmail(authentication.getName()).getId();

    return ListingResponseDto.from(listingService.findById(id, requestingUserId));
  }

  @GetMapping(path = "/{id}", version = "2")
  public ListingV2ResponseDto getV2(@PathVariable Long id, Authentication authentication) {

    Long requestingUserId =
        authentication == null ? null : userService.findByEmail(authentication.getName()).getId();

    Listing listing = listingService.findById(id, requestingUserId);

    boolean isOwner =
        requestingUserId != null && requestingUserId.equals(listing.getOwner().getId());

    return ListingV2ResponseDto.from(listing, isOwner);
  }

  @PutMapping(path = "/{id}", version = "1")
  public ListingResponseDto update(
      @PathVariable Long id,
      @Valid @RequestBody ListingRequestDto request,
      Authentication authentication) {

    Long requestingUserId = userService.findByEmail(authentication.getName()).getId();

    Listing listing = listingService.update(id, requestingUserId, request);

    return ListingResponseDto.from(listing);
  }

  @PutMapping(path = "/{id}", version = "2")
  public ListingV2ResponseDto updateV2(
      @PathVariable Long id,
      @Valid @RequestBody ListingV2RequestDto request,
      Authentication authentication) {

    String email = authentication.getName();
    Long requestingUserId = userService.findByEmail(email).getId();

    Listing listing = listingService.updateV2(id, requestingUserId, request);

    return ListingV2ResponseDto.from(listing, true);
  }

  @DeleteMapping(path = "/{id}", version = "1")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable Long id, Authentication authentication) {
    Long requestingUserId = userService.findByEmail(authentication.getName()).getId();
    listingService.delete(id, requestingUserId);
  }

  @DeleteMapping(path = "/{id}", version = "2")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteV2(@PathVariable Long id, Authentication authentication) {

    String email = authentication.getName();
    Long requestingUserId = userService.findByEmail(email).getId();

    listingService.delete(id, requestingUserId);
  }
}
