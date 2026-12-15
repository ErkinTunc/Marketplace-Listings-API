package com.app.listings.domain.repository;

import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

/**
 * Provides persistence and search operations for listings.
 */
public interface ListingRepository extends JpaRepository<Listing, Long> {

    /**
     * Searches listings using optional category and price filters.
     *
     * Filtering and pagination are performed by the database
     * to avoid loading the entire table into memory.
     *
     * @param category the category filter, or null
     * @param maxPrice the inclusive maximum price, or null
     * @param pageable the pagination parameters
     * @return a page of matching listings
     */
    @Query("""
            SELECT l FROM Listing l
            WHERE (:category IS NULL OR l.category = :category)
            AND (:maxPrice IS NULL OR l.price <= :maxPrice)
            """)
    Page<Listing> search(
            @Param("category") Category category,
            @Param("maxPrice") BigDecimal maxPrice,
            Pageable pageable);
}