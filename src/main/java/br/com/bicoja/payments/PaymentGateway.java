package br.com.bicoja.payments;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The company that moves the money. A real one can replace the demo implementation later. */
public interface PaymentGateway {

    PixCharge createPixCharge(UUID paymentId, BigDecimal amount, Instant expiresAt);

    void release(String reference);

    void refund(String reference, BigDecimal amount);
}
