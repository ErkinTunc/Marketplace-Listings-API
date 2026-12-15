package com.app.listings.web.dto;

import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import java.math.BigDecimal;
import java.time.Instant;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

/**
 * Represents the V2 response of a listing.
 *
 * <p>Public attributes are visible to everyone. Private attributes are only visible to the listing
 * owner.
 */
@JacksonXmlRootElement(localName = "listing")
public class ListingV2ResponseDto {

  // ----------- V1 Attributes ----------------

  private Long id;
  private String title;
  private String description;
  private BigDecimal price;
  private Category category;
  private Instant creationDate;

  // ----------- V2 Public Attributes ----------------

  private Boolean negotiable;

  // ----------- V2 Private Attributes ----------------

  private Boolean active;
  private String streetAddress;
  private String city;
  private String postalCode;
  private String country;
  private Double latitude;
  private Double longitude;

  // ------------- Constructor -------------------

  protected ListingV2ResponseDto() {
    // Default constructor
  }

  // ----------- Factory Method ------------------

  /**
   * Creates a V2 response DTO from a listing entity.
   *
   * <p>Public attributes are exposed to everyone. Private attributes are only exposed to the owner.
   *
   * @param listing the source listing entity
   * @param isOwner whether the requesting user owns the listing
   * @return the mapped response DTO, or null if listing is null
   */
  public static ListingV2ResponseDto from(Listing listing, boolean isOwner) {
    if (listing == null) {
      return null;
    }

    ListingV2ResponseDto dto =
        new ListingV2ResponseDto()
            .withId(listing.getId())
            .withTitle(listing.getTitle())
            .withDescription(listing.getDescription())
            .withPrice(listing.getPrice())
            .withCategory(listing.getCategory())
            .withCreationDate(listing.getCreationDate())
            .withNegotiable(listing.getNegotiable());

    if (isOwner) {
      dto.withActive(listing.isActive())
          .withStreetAddress(listing.getStreetAddress())
          .withCity(listing.getCity())
          .withPostalCode(listing.getPostalCode())
          .withCountry(listing.getCountry())
          .withLatitude(listing.getLatitude())
          .withLongitude(listing.getLongitude());
    }

    return dto;
  }

  // ----------- Getters/Setters ------------------

  public Long getId() {
    return id;
  }

  public ListingV2ResponseDto withId(Long id) {
    this.id = id;
    return this;
  }

  public String getTitle() {
    return title;
  }

  public ListingV2ResponseDto withTitle(String title) {
    this.title = title;
    return this;
  }

  public String getDescription() {
    return description;
  }

  public ListingV2ResponseDto withDescription(String description) {
    this.description = description;
    return this;
  }

  public BigDecimal getPrice() {
    return price;
  }

  public ListingV2ResponseDto withPrice(BigDecimal price) {
    this.price = price;
    return this;
  }

  public Category getCategory() {
    return category;
  }

  public ListingV2ResponseDto withCategory(Category category) {
    this.category = category;
    return this;
  }

  public Instant getCreationDate() {
    return creationDate;
  }

  public ListingV2ResponseDto withCreationDate(Instant creationDate) {
    this.creationDate = creationDate;
    return this;
  }

  public Boolean getNegotiable() {
    return negotiable;
  }

  public ListingV2ResponseDto withNegotiable(Boolean negotiable) {
    this.negotiable = negotiable;
    return this;
  }

  public Boolean getActive() {
    return active;
  }

  public ListingV2ResponseDto withActive(Boolean active) {
    this.active = active;
    return this;
  }

  public String getStreetAddress() {
    return streetAddress;
  }

  public ListingV2ResponseDto withStreetAddress(String streetAddress) {
    this.streetAddress = streetAddress;
    return this;
  }

  public String getCity() {
    return city;
  }

  public ListingV2ResponseDto withCity(String city) {
    this.city = city;
    return this;
  }

  public String getPostalCode() {
    return postalCode;
  }

  public ListingV2ResponseDto withPostalCode(String postalCode) {
    this.postalCode = postalCode;
    return this;
  }

  public String getCountry() {
    return country;
  }

  public ListingV2ResponseDto withCountry(String country) {
    this.country = country;
    return this;
  }

  public Double getLatitude() {
    return latitude;
  }

  public ListingV2ResponseDto withLatitude(Double latitude) {
    this.latitude = latitude;
    return this;
  }

  public Double getLongitude() {
    return longitude;
  }

  public ListingV2ResponseDto withLongitude(Double longitude) {
    this.longitude = longitude;
    return this;
  }
}
