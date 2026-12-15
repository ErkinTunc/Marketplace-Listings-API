package com.app.listings.web.dto;

import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;

import java.math.BigDecimal;
import java.time.Instant;

import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

/**
 * Represents the public V1 response of a listing.
 *
 * Separates the API contract from the persistence model
 * to prevent exposure of private listing attributes.
 */
@JacksonXmlRootElement(localName = "listing")
public class ListingResponseDto {

    // ----------- Attributes ----------------

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private Category category;
    private Instant creationDate;

    // ------------- Constructor -------------------

    protected ListingResponseDto() {
        // Default constructor
    }

    // ----------- Factory Method ------------------

    /**
     * Creates a V1 response DTO from a listing entity.
     *
     * Only public attributes are exposed to preserve
     * the V1 API contract.
     *
     * @param listing the source listing entity
     * @return the mapped response DTO, or null if listing is null
     */
    public static ListingResponseDto from(Listing listing) {
        if (listing == null) {
            return null;
        }

        return new ListingResponseDto()
                .withId(listing.getId())
                .withTitle(listing.getTitle())
                .withDescription(listing.getDescription())
                .withPrice(listing.getPrice())
                .withCategory(listing.getCategory())
                .withCreationDate(listing.getCreationDate());
    }

    // ----------- Getters/Setters ------------------

    public Long getId() {
        return id;
    }

    public ListingResponseDto withId(Long id) {
        this.id = id;
        return this;
    }

    public String getTitle() {
        return title;
    }

    public ListingResponseDto withTitle(String title) {
        this.title = title;
        return this;
    }

    public String getDescription() {
        return description;
    }

    public ListingResponseDto withDescription(String description) {
        this.description = description;
        return this;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public ListingResponseDto withPrice(BigDecimal price) {
        this.price = price;
        return this;
    }

    public Category getCategory() {
        return category;
    }

    public ListingResponseDto withCategory(Category category) {
        this.category = category;
        return this;
    }

    public Instant getCreationDate() {
        return creationDate;
    }

    public ListingResponseDto withCreationDate(Instant creationDate) {
        this.creationDate = creationDate;
        return this;
    }
}