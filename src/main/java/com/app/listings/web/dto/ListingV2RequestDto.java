package com.app.listings.web.dto;

import com.app.listings.domain.Category;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class ListingV2RequestDto {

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

    private Boolean negotiable;

    @Size(max = 255)
    private String streetAddress;

    @Size(max = 100)
    private String city;

    @Size(max = 20)
    private String postalCode;

    @Size(max = 100)
    private String country;

    private Double latitude;

    private Double longitude;

    protected ListingV2RequestDto() {
        // needed by Jackson
    }

    public String getTitle() {
        return title;
    }

    public ListingV2RequestDto withTitle(String title) {
        this.title = title;
        return this;
    }

    public String getDescription() {
        return description;
    }

    public ListingV2RequestDto withDescription(String description) {
        this.description = description;
        return this;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public ListingV2RequestDto withPrice(BigDecimal price) {
        this.price = price;
        return this;
    }

    public Category getCategory() {
        return category;
    }

    public ListingV2RequestDto withCategory(Category category) {
        this.category = category;
        return this;
    }

    public Boolean getNegotiable() {
        return negotiable;
    }

    public ListingV2RequestDto withNegotiable(Boolean negotiable) {
        this.negotiable = negotiable;
        return this;
    }

    public String getStreetAddress() {
        return streetAddress;
    }

    public ListingV2RequestDto withStreetAddress(String streetAddress) {
        this.streetAddress = streetAddress;
        return this;
    }

    public String getCity() {
        return city;
    }

    public ListingV2RequestDto withCity(String city) {
        this.city = city;
        return this;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public ListingV2RequestDto withPostalCode(String postalCode) {
        this.postalCode = postalCode;
        return this;
    }

    public String getCountry() {
        return country;
    }

    public ListingV2RequestDto withCountry(String country) {
        this.country = country;
        return this;
    }

    public Double getLatitude() {
        return latitude;
    }

    public ListingV2RequestDto withLatitude(Double latitude) {
        this.latitude = latitude;
        return this;
    }

    public Double getLongitude() {
        return longitude;
    }

    public ListingV2RequestDto withLongitude(Double longitude) {
        this.longitude = longitude;
        return this;
    }
}