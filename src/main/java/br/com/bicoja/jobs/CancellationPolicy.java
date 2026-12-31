package br.com.bicoja.jobs;

import br.com.bicoja.shared.error.ApiException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/** Decides how much of the payment goes back when the client cancels: the earlier, the more. */
@Component
public class CancellationPolicy {

    private static final Duration FULL_REFUND_NOTICE = Duration.ofHours(6);
    private static final Duration SHORT_NOTICE = Duration.ofHours(2);

    /** The percentage of the price to refund. An open job has no payment, so nothing goes back. */
    public int refundPercent(JobStatus status, Instant startsAt, Instant now) {
        return switch (status) {
            case OPEN -> 0;
            case HIRED -> percentByNotice(Duration.between(now, startsAt));
            case IN_PROGRESS -> 50;
            case AWAITING_CONFIRMATION, DISPUTED, COMPLETED, CANCELED ->
                    throw ApiException.conflict("Este pedido não pode mais ser cancelado");
        };
    }

    private static int percentByNotice(Duration notice) {
        if (notice.compareTo(FULL_REFUND_NOTICE) > 0) {
            return 100;
        }

        return notice.compareTo(SHORT_NOTICE) >= 0 ? 90 : 80;
    }
}
