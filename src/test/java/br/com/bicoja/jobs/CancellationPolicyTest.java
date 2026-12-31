package br.com.bicoja.jobs;

import br.com.bicoja.shared.error.ApiException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CancellationPolicyTest {

    private static final Instant STARTS_AT = Instant.parse("2026-12-31T12:00:00Z");

    private final CancellationPolicy policy = new CancellationPolicy();

    @ParameterizedTest
    @CsvSource({
            "HIRED, 05:59:00, 100",
            "HIRED, 05:59:59, 100",
            "HIRED, 06:00:00, 90",
            "HIRED, 10:00:00, 90",
            "HIRED, 10:00:01, 80",
            "HIRED, 10:01:00, 80",
            "HIRED, 12:30:00, 80",
            "IN_PROGRESS, 11:30:00, 50",
            "IN_PROGRESS, 12:30:00, 50",
            "OPEN, 05:00:00, 0",
            "OPEN, 12:30:00, 0"
    })
    void refundPercent(JobStatus status, String time, int expected) {
        assertEquals(expected, policy.refundPercent(status, STARTS_AT, at(time)));
    }

    @ParameterizedTest
    @EnumSource(names = {"AWAITING_CONFIRMATION", "DISPUTED", "COMPLETED", "CANCELED"})
    void refundPercent_whenTooLateToCancel_isConflict(JobStatus status) {
        ApiException refused = assertThrows(ApiException.class,
                () -> policy.refundPercent(status, STARTS_AT, at("05:00:00")));

        assertEquals(HttpStatus.CONFLICT, refused.getStatus());
        assertEquals("Este pedido não pode mais ser cancelado", refused.getMessage());
    }

    private static Instant at(String time) {
        return Instant.parse("2026-12-31T" + time + "Z");
    }
}
