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
     * Searches listings visible to the requesting user.
     *
     * Hidden listings are only visible to their owner.
     * Filtering is applied before pagination.
     *
     * @param category         the optional category filter
     * @param maxPrice         the inclusive maximum price
     * @param requestingUserId the caller ID, or null for anonymous users
     * @param pageable         the pagination parameters
     * @return a page of visible matching listings
     */
    @Query("""
            SELECT l FROM Listing l
            WHERE (:category IS NULL OR l.category = :category)
            AND (:maxPrice IS NULL OR l.price <= :maxPrice)
            AND (l.active = true OR l.owner.id = :requestingUserId)
            """)
    Page<Listing> search(
            @Param("category") Category category,
            @Param("maxPrice") BigDecimal maxPrice,
            @Param("requestingUserId") Long requestingUserId,
            Pageable pageable);
}