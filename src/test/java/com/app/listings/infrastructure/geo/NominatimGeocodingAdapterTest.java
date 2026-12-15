package com.app.listings.infrastructure.geo;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the geocoding adapter without calling
 * the external Nominatim API.
 */
@DisplayName("Nominatim Geocoding Adapter")
class NominatimGeocodingAdapterTest {

    // ------------- Constants -------------------

    private static final String LOCAL_HOST = "127.0.0.1";
    private static final String SEARCH_PATH = "/search";

    private static final int RANDOM_PORT = 0;
    private static final int TIMEOUT_MS = 3000;
    private static final int IMMEDIATE_STOP = 0;

    private static final double COORDINATE_TOLERANCE = 0.0001;

    // ------------- Attributes -------------------

    private HttpServer server;
    private NominatimGeocodingAdapter adapter;

    // ------------- Setup / Teardown -------------------

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(
                new InetSocketAddress(LOCAL_HOST, RANDOM_PORT), 0);

        server.start();

        adapter = new NominatimGeocodingAdapter(
                "http://" + LOCAL_HOST + ":" + server.getAddress().getPort(),
                TIMEOUT_MS);
    }

    @AfterEach
    void tearDown() {
        server.stop(IMMEDIATE_STOP);
    }

    // ------------- Tests -------------------

    @Test
    @DisplayName("Returns coordinates when the address is found")
    void shouldReturnCoordinates() {
        respond(HttpStatus.OK, """
                [{
                    "place_id": 78,
                    "lat": "48.8566",
                    "lon": "2.3522",
                    "display_name": "Paris, France"
                }]
                """);

        var result = adapter.geocode("Paris, France");

        assertTrue(result.isPresent());

        assertEquals(
                48.8566,
                result.get().latitude(),
                COORDINATE_TOLERANCE);

        assertEquals(
                2.3522,
                result.get().longitude(),
                COORDINATE_TOLERANCE);
    }

    @Test
    @DisplayName("Returns empty when the address is not found")
    void shouldReturnEmptyWhenAddressNotFound() {
        respond(HttpStatus.OK, "[]");

        assertTrue(adapter.geocode("Unknown address").isEmpty());
    }

    @Test
    @DisplayName("Propagates an exception when the geocoder is unavailable")
    void shouldPropagateHttpError() {
        respond(HttpStatus.SERVICE_UNAVAILABLE, "{}");

        assertThrows(
                RestClientException.class,
                () -> adapter.geocode("Paris"));
    }

    // ------------- Private Methods -------------------

    /**
     * Configures a controlled HTTP response for the test.
     *
     * @param status the HTTP response status
     * @param body   the JSON response body
     */
    private void respond(HttpStatus status, String body) {
        server.createContext(SEARCH_PATH, exchange -> {
            byte[] response = body.getBytes(StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    HttpHeaders.CONTENT_TYPE,
                    MediaType.APPLICATION_JSON_VALUE);

            exchange.sendResponseHeaders(status.value(), response.length);

            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
    }
}