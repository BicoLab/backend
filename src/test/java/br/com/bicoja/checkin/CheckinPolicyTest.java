package br.com.bicoja.checkin;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CheckinPolicyTest {

    private final CheckinPolicy policy = new CheckinPolicy();

    @ParameterizedTest
    @CsvSource({
            "50, 10, AUTO_ACCEPT",
            "100, 10, AUTO_ACCEPT",
            "50, 100, AUTO_ACCEPT",
            "150, 10, PHOTO_REQUIRED",
            "300, 10, PHOTO_REQUIRED",
            "301, 10, REFUSED",
            "50, 250, PHOTO_REQUIRED",
            "301, 250, PHOTO_REQUIRED",
            "50, , PHOTO_REQUIRED",
            ", , PHOTO_REQUIRED"
    })
    void decide(Double distanceMeters, Double accuracyMeters, CheckinDecision expected) {
        assertEquals(expected, policy.decide(distanceMeters, accuracyMeters));
    }
}
