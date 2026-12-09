package com.app.listings.web.dto;

import com.app.listings.domain.Category;
import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Represents the V1 input contract for creating and updating a listing.
 *
 * Validates client input and prevents clients from assigning
 * server-managed attributes such as id, owner and creationDate.
 */
public class ListingRequestDto {

    // ----------- Attributes ----------------

    @NotBlank
    @Size(max = 120)
    private String title;

    @Size(max = 2000)
    private String description;

    @NotNull
    @Positive
    private BigDecimal price;

    @NotNull
    private Category category;

    /**
     * Optional visibility flag.
     * A null value preserves the existing state during an update.
     * New listings are always active.
     */
    private Boolean active;

    // ------------- Constructor -------------------

    protected ListingRequestDto() {
        // needed by Jackson
    }

    // ----------- Getters/Setters ------------------

    public String getTitle() {
        return title;
    }

    public ListingRequestDto withTitle(String title) {
        this.title = title;
        return this;
    }

    public String getDescription() {
        return description;
    }

    public ListingRequestDto withDescription(String description) {
        this.description = description;
        return this;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public ListingRequestDto withPrice(BigDecimal price) {
        this.price = price;
        return this;
    }

    public Category getCategory() {
        return category;
    }

    public ListingRequestDto withCategory(Category category) {
        this.category = category;
        return this;
    }

    public Boolean getActive() {
        return active;
    }

    public ListingRequestDto withActive(Boolean active) {
        this.active = active;
        return this;
    }

}
