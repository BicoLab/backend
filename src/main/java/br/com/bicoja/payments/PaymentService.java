package br.com.bicoja.payments;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobService;
import br.com.bicoja.jobs.JobStatus;
import br.com.bicoja.shared.error.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Duration PIX_VALIDITY = Duration.ofMinutes(30);

    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final JobService jobService;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final BigDecimal commissionRate;

    public PaymentService(PaymentRepository payments, PaymentGateway gateway, JobService jobService,
                          ApplicationEventPublisher events, Clock clock,
                          @Value("${bicoja.commission-rate}") BigDecimal commissionRate) {
        this.payments = payments;
        this.gateway = gateway;
        this.jobService = jobService;
        this.events = events;
        this.clock = clock;
        this.commissionRate = commissionRate;
    }

    /** Creates the Pix that hires an applicant. The caller must hold the lock on the job. */
    @Transactional
    public Payment createCharge(Job job, UUID applicationId) {
        Instant now = Instant.now(clock);
        payments.findByJobIdAndStatus(job.getId(), PaymentStatus.AWAITING_PAYMENT)
                .ifPresent(pending -> expireOrRefuse(pending, now));
        UUID paymentId = UUID.randomUUID();
        BigDecimal amount = job.getPrice();
        BigDecimal commission = commissionOn(amount);
        PixCharge charge = gateway.createPixCharge(paymentId, amount, now.plus(PIX_VALIDITY));

        return payments.save(new Payment(paymentId, job.getId(), applicationId, amount, commission, charge, now));
    }

    /** The app's part of an amount that goes to a professional. */
    public BigDecimal commissionOn(BigDecimal amount) {
        return amount.multiply(commissionRate).setScale(2, RoundingMode.HALF_UP);
    }

    /** The Pix was paid: keeps the money and announces it, so the applicant gets hired. */
    @Transactional
    public Payment markPaid(UUID paymentId) {
        UUID jobId = payments.findJobId(paymentId).orElseThrow(PaymentService::notFound);
        Job job = jobService.getForUpdate(jobId);
        Payment payment = payments.findById(paymentId).orElseThrow(PaymentService::notFound);
        if (payment.expiredAt(Instant.now(clock))) {
            throw ApiException.conflict("Este Pix expirou. Escolha o profissional de novo para gerar outro.");
        }
        if (payment.getStatus() != PaymentStatus.AWAITING_PAYMENT) {
            throw ApiException.conflict("Este Pix já foi pago");
        }
        if (job.getStatus() != JobStatus.OPEN) {
            throw ApiException.conflict("Este pedido não está mais aberto");
        }
        payment.hold();
        events.publishEvent(new PaymentReceived(jobId, payment.getApplicationId()));

        return payment;
    }

    /** Sends the money of a finished job to the professional. */
    @Transactional
    public Payment release(UUID jobId) {
        Payment payment = requireHeld(jobId);
        payment.release();
        gateway.release(payment.getReference());

        return payment;
    }

    /** Gives all or part of the money back to the client. */
    @Transactional
    public Payment refund(UUID jobId, BigDecimal amount) {
        Payment payment = requireHeld(jobId);
        payment.refund(amount);
        gateway.refund(payment.getReference(), amount);

        return payment;
    }

    /** Closes the charges nobody paid in time and returns how many there were. */
    @Transactional
    public int expireCharges() {
        return payments.expireUntil(Instant.now(clock));
    }

    /** The most recent payment of the job, if someone was ever chosen for it. */
    @Transactional(readOnly = true)
    public Optional<Payment> findLatest(UUID jobId) {
        return payments.findFirstByJobIdOrderByCreatedAtDesc(jobId);
    }

    private void expireOrRefuse(Payment pending, Instant now) {
        if (!pending.expiredAt(now)) {
            throw ApiException.conflict("Já existe um pagamento em andamento para este pedido");
        }
        pending.expire();
        // Hibernate inserts before it updates, and the database allows one live payment per job.
        payments.flush();
    }

    private Payment requireHeld(UUID jobId) {
        return payments.findByJobIdAndStatus(jobId, PaymentStatus.HELD)
                .orElseThrow(() -> ApiException.conflict("Este pedido não tem pagamento guardado"));
    }

    private static ApiException notFound() {
        return ApiException.notFound("Pagamento não encontrado");
    }
}
