package br.com.bicoja.jobs;

import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.payments.Payment;
import br.com.bicoja.payments.PaymentService;
import br.com.bicoja.payments.WalletEntryType;
import br.com.bicoja.payments.WalletService;
import br.com.bicoja.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** The end of a job: the professional finishes it, the client confirms and the money is released. */
@Service
public class JobCompletionService {

    private static final Duration CONFIRMATION_TIME = Duration.ofHours(24);

    private final JobService jobService;
    private final PaymentService paymentService;
    private final WalletService walletService;
    private final NotificationSender notifications;
    private final Clock clock;

    public JobCompletionService(JobService jobService, PaymentService paymentService, WalletService walletService,
                                NotificationSender notifications, Clock clock) {
        this.jobService = jobService;
        this.paymentService = paymentService;
        this.walletService = walletService;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** The professional says the work is done. */
    @Transactional
    public void finish(UUID professionalId, UUID jobId) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(professionalId) != JobRole.PROFESSIONAL) {
            throw ApiException.forbidden("Só o profissional contratado pode concluir o serviço");
        }
        if (job.getStatus() != JobStatus.IN_PROGRESS) {
            throw ApiException.conflict("Este serviço não está em andamento");
        }
        jobService.transition(job, JobStatus.AWAITING_CONFIRMATION);
        notifications.send(job.getClientId(), "Confirme a conclusão do serviço", job.getTitle());
    }

    /** The client agrees that the work is done. */
    @Transactional
    public void confirm(UUID clientId, UUID jobId) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode confirmar a conclusão");
        }
        if (job.getStatus() != JobStatus.AWAITING_CONFIRMATION) {
            throw ApiException.conflict("Este serviço não está aguardando confirmação");
        }
        complete(job);
    }

    /** Confirms the jobs whose client did not answer in time and returns how many there were. */
    @Transactional
    public int autoConfirmExpired() {
        int confirmed = 0;
        for (UUID jobId : jobService.findIdsFinishedUntil(confirmationCutoff())) {
            Job job = jobService.getForUpdate(jobId);
            // The client may have answered while this waited for the lock.
            if (job.getStatus() == JobStatus.AWAITING_CONFIRMATION) {
                complete(job);
                confirmed++;
            }
        }

        return confirmed;
    }

    /** Whether the client's time to confirm or dispute has run out. False while the job is not finished. */
    public boolean confirmationTimeIsOver(Job job) {
        return job.getFinishedAt() != null && !job.getFinishedAt().isAfter(confirmationCutoff());
    }

    /** Closes the job and pays the professional. The caller must hold the lock on the job. */
    @Transactional
    public void complete(Job job) {
        jobService.transition(job, JobStatus.COMPLETED);
        Payment payment = paymentService.release(job.getId());
        UUID professionalId = job.getHiredProfessionalId();
        walletService.credit(professionalId, payment.getNet(), job.getId(), WalletEntryType.JOB_PAYMENT);
        notifications.send(professionalId, "Pagamento liberado", job.getTitle());
    }

    /** Jobs finished at this moment or earlier have run out of time for an answer. */
    private Instant confirmationCutoff() {
        return Instant.now(clock).minus(CONFIRMATION_TIME);
    }
}
