package br.com.bicoja.disputes;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobCompletionService;
import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.jobs.JobService;
import br.com.bicoja.jobs.JobStatus;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.payments.PaymentService;
import br.com.bicoja.shared.error.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** "Algo ficou faltando": the payment stays held until the team decides who gets it. */
@Service
public class DisputeService {

    private final DisputeRepository disputes;
    private final JobService jobService;
    private final JobCompletionService completionService;
    private final PaymentService paymentService;
    private final NotificationSender notifications;
    private final Clock clock;

    public DisputeService(DisputeRepository disputes, JobService jobService, JobCompletionService completionService,
                          PaymentService paymentService, NotificationSender notifications, Clock clock) {
        this.disputes = disputes;
        this.jobService = jobService;
        this.completionService = completionService;
        this.paymentService = paymentService;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** The client does not agree that the work is done. */
    @Transactional
    public Dispute open(UUID clientId, UUID jobId, DisputeReason reason, String description) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode contestar a conclusão");
        }
        if (completionService.confirmationTimeIsOver(job)) {
            throw ApiException.conflict("O prazo para contestar terminou");
        }
        if (job.getStatus() != JobStatus.AWAITING_CONFIRMATION) {
            throw ApiException.conflict("Este serviço não está aguardando confirmação");
        }
        jobService.transition(job, JobStatus.DISPUTED);
        String code = "C-%03d".formatted(disputes.nextCodeNumber());
        Dispute dispute = disputes.save(
                new Dispute(code, jobId, clientId, reason, description, Instant.now(clock)));
        notifications.send(job.getHiredProfessionalId(), "O contratante contestou a conclusão", job.getTitle());

        return dispute;
    }

    /** The professional tells their side, once. */
    @Transactional
    public void respond(UUID professionalId, UUID jobId, String response) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(professionalId) != JobRole.PROFESSIONAL) {
            throw ApiException.forbidden("Só o profissional contratado pode responder à contestação");
        }
        Dispute dispute = disputes.findByJobId(jobId)
                .orElseThrow(() -> ApiException.conflict("Este pedido não tem contestação"));
        requireOpen(dispute);
        if (dispute.getProfessionalResponse() != null) {
            throw ApiException.conflict("Você já respondeu a esta contestação");
        }
        dispute.respond(response);
    }

    /** The team's final word: pays the professional or gives everything back to the client. */
    @Transactional
    public void decide(UUID adminId, UUID disputeId, DisputeDecision decision, String note) {
        UUID jobId = disputes.findJobId(disputeId).orElseThrow(DisputeService::notFound);
        Job job = jobService.getForUpdate(jobId);
        Dispute dispute = disputes.findById(disputeId).orElseThrow(DisputeService::notFound);
        requireOpen(dispute);
        dispute.resolve(decision, note, adminId, Instant.now(clock));
        switch (decision) {
            case RELEASE -> release(job);
            case REFUND -> refund(job);
        }
    }

    /** A null status brings them all. */
    @Transactional(readOnly = true)
    public Page<Dispute> search(DisputeStatus status, Pageable pageable) {
        return disputes.search(status, pageable);
    }

    @Transactional(readOnly = true)
    public Optional<Dispute> findByJob(UUID jobId) {
        return disputes.findByJobId(jobId);
    }

    private void release(Job job) {
        completionService.complete(job);
        notifications.send(job.getClientId(), "Contestação decidida: pagamento liberado ao profissional",
                job.getTitle());
    }

    private void refund(Job job) {
        jobService.transition(job, JobStatus.CANCELED);
        paymentService.refund(job.getId(), job.getPrice());
        String subject = "Contestação decidida: pagamento devolvido ao contratante";
        notifications.send(job.getClientId(), subject, job.getTitle());
        notifications.send(job.getHiredProfessionalId(), subject, job.getTitle());
    }

    private static void requireOpen(Dispute dispute) {
        if (dispute.getStatus() != DisputeStatus.OPEN) {
            throw ApiException.conflict("Esta contestação já foi decidida");
        }
    }

    private static ApiException notFound() {
        return ApiException.notFound("Contestação não encontrada");
    }
}
