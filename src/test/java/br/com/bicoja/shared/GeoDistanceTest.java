package br.com.bicoja.shared;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GeoDistanceTest {

    @Test
    void samePoint_isZero() {
        assertEquals(0, GeoDistance.meters(-15.5961, -56.0967, -15.5961, -56.0967));
    }

    @Test
    void pracaAlencastroToShoppingPantanal_isAbout2690Meters() {
        assertEquals(2690, GeoDistance.meters(-15.5961, -56.0967, -15.5833, -56.0754), 50);
    }
}
