package com.app.listings.application.port;

import java.util.Optional;

/**
 * Resolves a geographical address into GPS coordinates.
 */
public interface GeocodingPort {

    // ------------- Public Methods -------------------

    /**
     * Resolves an address into coordinates, if found.
     *
     * @param address the geographical address
     * @return optional GPS coordinates
     */
    Optional<Coordinates> geocode(String address);

    // ------------- Records -------------------

    record Coordinates(double latitude, double longitude) {
    }
}