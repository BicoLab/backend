package br.com.bicoja.jobs;

import br.com.bicoja.jobs.dto.CancellationResult;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.payments.PaymentService;
import br.com.bicoja.payments.WalletEntryType;
import br.com.bicoja.payments.WalletService;
import br.com.bicoja.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** The client gives up on a job: the refund depends on how early that happens. */
@Service
public class CancellationService {

    private final JobService jobService;
    private final CancellationPolicy policy;
    private final PaymentService paymentService;
    private final WalletService walletService;
    private final NotificationSender notifications;
    private final Clock clock;

    public CancellationService(JobService jobService, CancellationPolicy policy, PaymentService paymentService,
                               WalletService walletService, NotificationSender notifications, Clock clock) {
        this.jobService = jobService;
        this.policy = policy;
        this.paymentService = paymentService;
        this.walletService = walletService;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** How much would go back if the client canceled now. */
    @Transactional(readOnly = true)
    public CancellationResult preview(UUID clientId, UUID jobId) {
        return calculate(clientId, jobService.get(jobId));
    }

    @Transactional
    public CancellationResult cancel(UUID clientId, UUID jobId) {
        Job job = jobService.getForUpdate(jobId);
        CancellationResult result = calculate(clientId, job);
        if (job.getStatus() != JobStatus.OPEN) {
            settle(job, result);
        }
        jobService.transition(job, JobStatus.CANCELED);

        return result;
    }

    private CancellationResult calculate(UUID clientId, Job job) {
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode cancelar");
        }
        int percent = policy.refundPercent(job.getStatus(), job.getStartsAt(), Instant.now(clock));
        if (job.getStatus() == JobStatus.OPEN) {
            return CancellationResult.nothingPaid();
        }
        BigDecimal refunded = job.getPrice().multiply(BigDecimal.valueOf(percent))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        return new CancellationResult(percent, refunded, job.getPrice().subtract(refunded));
    }

    /** Refunds the client and gives the professional what is left, without the commission. */
    private void settle(Job job, CancellationResult result) {
        UUID professionalId = job.getHiredProfessionalId();
        paymentService.refund(job.getId(), result.refunded());
        BigDecimal compensation = result.retained().subtract(paymentService.commissionOn(result.retained()));
        if (compensation.signum() > 0) {
            walletService.credit(professionalId, compensation, job.getId(), WalletEntryType.CANCELLATION_RETAINED);
        }
        notifications.send(professionalId, "Serviço cancelado pelo contratante", job.getTitle());
    }
}
