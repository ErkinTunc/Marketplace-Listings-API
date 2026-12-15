package com.app.listings.infrastructure.geo;

import com.app.listings.application.port.GeocodingPort;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/**
 * Resolves geographical addresses using the Nominatim API.
 * External HTTP calls are bounded by configurable timeouts.
 */
@Component
public class NominatimGeocodingAdapter implements GeocodingPort {

    // ------------- Attributes -------------------

    private final RestClient restClient;

    // ------------- Constructor -------------------

    public NominatimGeocodingAdapter(
            @Value("${listings.geo.endpoint}") String endpoint,
            @Value("${listings.geo.timeout-ms}") int timeoutMs) {

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);

        this.restClient = RestClient.builder()
                .baseUrl(endpoint)
                .requestFactory(requestFactory)
                .defaultHeader(
                        HttpHeaders.USER_AGENT,
                        "Marketplace-Listings-API/1.0")
                .build();
    }

    // ------------- Public Methods -------------------

    /**
     * Queries Nominatim and converts the first result
     * into geographical coordinates.
     *
     * @param address the geographical address
     * @return optional GPS coordinates
     */
    @Override
    public Optional<Coordinates> geocode(String address) {

        NominatimResult[] results = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/search")
                        .queryParam("format", "json")
                        .queryParam("limit", 1)
                        .queryParam("q", "{address}")
                        .build(address))
                .retrieve()
                .body(NominatimResult[].class);

        if (results == null || results.length == 0) {
            return Optional.empty();
        }

        NominatimResult result = results[0];

        if (result == null || result.lat() == null || result.lon() == null) {
            throw new RestClientException("Missing geocoding coordinates");
        }

        try {
            double latitude = Double.parseDouble(result.lat());
            double longitude = Double.parseDouble(result.lon());

            if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                    || latitude < -90 || latitude > 90
                    || longitude < -180 || longitude > 180) {

                throw new RestClientException("Invalid geocoding coordinates");
            }

            return Optional.of(new Coordinates(latitude, longitude));

        } catch (NumberFormatException exception) {
            throw new RestClientException(
                    "Invalid geocoding response", exception);
        }
    }

    // ------------- Records -------------------

    private record NominatimResult(String lat, String lon) {
    }
}