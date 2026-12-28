package br.com.bicoja.payments;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Demo implementation: approves everything and moves no money. */
@Component
public class FakePaymentGateway implements PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    @Override
    public PixCharge createPixCharge(UUID paymentId, BigDecimal amount, Instant expiresAt) {
        return new PixCharge("FAKE-" + UUID.randomUUID(), sampleCode(paymentId, amount), expiresAt);
    }

    @Override
    public void release(String reference) {
        log.info("Simulated release of {}", reference);
    }

    @Override
    public void refund(String reference, BigDecimal amount) {
        log.info("Simulated refund of {} from {}", amount, reference);
    }

    /** Looks like a real Pix code, but the checksum at the end is not valid, so no bank accepts it. */
    private static String sampleCode(UUID paymentId, BigDecimal amount) {
        String value = amount.toPlainString();

        return "00020126580014br.gov.bcb.pix0136" + paymentId
                + "520400005303986" + "54%02d%s".formatted(value.length(), value)
                + "5802BR5907BICO JA6006CUIABA62070503***63040000";
    }
}
