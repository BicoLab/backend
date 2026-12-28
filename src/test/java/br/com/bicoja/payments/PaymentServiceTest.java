package br.com.bicoja.payments;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-28T12:00:00Z");
    private static final Instant IN_30_MINUTES = Instant.parse("2026-12-28T12:30:00Z");

    private final PaymentGateway gateway = mock();
    private final PaymentRepository payments = mock();
    private final PaymentService service = new PaymentService(payments, gateway, mock(JobService.class),
            mock(ApplicationEventPublisher.class), Clock.fixed(NOW, ZoneOffset.UTC), new BigDecimal("0.05"));

    @BeforeEach
    void echoWhatIsSaved() {
        when(payments.save(any())).thenAnswer(call -> call.getArgument(0));
        when(payments.findByJobIdAndStatus(any(), any())).thenReturn(Optional.empty());
        when(gateway.createPixCharge(any(), any(), any()))
                .thenReturn(new PixCharge("REF-1", "pix-code", IN_30_MINUTES));
    }

    @ParameterizedTest
    @CsvSource({"150.00, 7.50, 142.50", "99.99, 5.00, 94.99", "200.00, 10.00, 190.00"})
    void createCharge_splitsThePriceIntoCommissionAndNet(BigDecimal price, BigDecimal commission, BigDecimal net) {
        Payment payment = service.createCharge(job(price), UUID.randomUUID());

        assertEquals(price, payment.getAmount());
        assertEquals(commission, payment.getCommission());
        assertEquals(net, payment.getNet());
    }

    @Test
    void createCharge_isValidFor30Minutes() {
        Payment payment = service.createCharge(job(new BigDecimal("150.00")), UUID.randomUUID());

        assertEquals(PaymentStatus.AWAITING_PAYMENT, payment.getStatus());
        assertEquals("REF-1", payment.getReference());
        assertEquals("pix-code", payment.getPixCode());
        assertEquals(IN_30_MINUTES, payment.getExpiresAt());
        verify(gateway).createPixCharge(eq(payment.getId()), eq(new BigDecimal("150.00")), eq(IN_30_MINUTES));
    }

    @Test
    void release_paysTheProfessional() {
        Payment held = heldPayment();

        service.release(held.getJobId());

        assertEquals(PaymentStatus.RELEASED, held.getStatus());
        verify(gateway).release("REF-1");
    }

    @Test
    void refund_wholeAmount_isRefunded() {
        Payment held = heldPayment();

        service.refund(held.getJobId(), new BigDecimal("200.0"));

        assertEquals(PaymentStatus.REFUNDED, held.getStatus());
        verify(gateway).refund("REF-1", new BigDecimal("200.0"));
    }

    @Test
    void refund_partOfTheAmount_isPartiallyRefunded() {
        Payment held = heldPayment();

        service.refund(held.getJobId(), new BigDecimal("160.00"));

        assertEquals(PaymentStatus.PARTIALLY_REFUNDED, held.getStatus());
        assertEquals(new BigDecimal("160.00"), held.getRefundedAmount());
    }

    private Payment heldPayment() {
        Payment payment = service.createCharge(job(new BigDecimal("200.00")), UUID.randomUUID());
        payment.hold();
        when(payments.findByJobIdAndStatus(payment.getJobId(), PaymentStatus.HELD)).thenReturn(Optional.of(payment));

        return payment;
    }

    private static Job job(BigDecimal price) {
        Job job = mock();
        when(job.getId()).thenReturn(UUID.randomUUID());
        when(job.getPrice()).thenReturn(price);

        return job;
    }
}
