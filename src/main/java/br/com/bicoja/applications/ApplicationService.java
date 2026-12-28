package br.com.bicoja.applications;

import br.com.bicoja.applications.dto.ApplicantView;
import br.com.bicoja.applications.dto.HireResponse;
import br.com.bicoja.applications.dto.MyApplicationView;
import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.jobs.JobService;
import br.com.bicoja.jobs.JobStatus;
import br.com.bicoja.jobs.dto.JobSummary;
import br.com.bicoja.jobs.dto.PersonRef;
import br.com.bicoja.messages.Conversation;
import br.com.bicoja.messages.MessageService;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.payments.PaymentReceived;
import br.com.bicoja.payments.PaymentService;
import br.com.bicoja.shared.GeoDistance;
import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.users.ProfessionalProfile;
import br.com.bicoja.users.ProfessionalProfileService;
import br.com.bicoja.users.User;
import br.com.bicoja.users.UserService;
import br.com.bicoja.users.dto.RatingSummary;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ApplicationService {

    private final JobApplicationRepository applications;
    private final JobService jobService;
    private final MessageService messageService;
    private final PaymentService paymentService;
    private final UserService userService;
    private final ProfessionalProfileService profiles;
    private final NotificationSender notifications;
    private final Clock clock;

    public ApplicationService(JobApplicationRepository applications, JobService jobService,
                              MessageService messageService, PaymentService paymentService,
                              UserService userService, ProfessionalProfileService profiles,
                              NotificationSender notifications, Clock clock) {
        this.applications = applications;
        this.jobService = jobService;
        this.messageService = messageService;
        this.paymentService = paymentService;
        this.userService = userService;
        this.profiles = profiles;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** Applies to an open job, opens the conversation with the client and tells them. */
    @Transactional
    public JobApplication apply(UUID professionalId, UUID jobId, String firstMessage) {
        User professional = userService.requireActive(professionalId);
        profiles.requireProfile(professionalId);
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(professionalId) == JobRole.CLIENT) {
            throw ApiException.unprocessable("Você não pode se candidatar ao seu próprio pedido");
        }
        if (job.getStatus() != JobStatus.OPEN) {
            throw ApiException.conflict("Este pedido não está mais aberto");
        }
        if (applications.existsByJobIdAndProfessionalId(jobId, professionalId)) {
            throw ApiException.conflict("Você já se candidatou a este pedido");
        }
        Conversation conversation = messageService.open(job, professionalId, firstMessage);
        JobApplication application = applications.save(
                new JobApplication(jobId, professionalId, conversation.getId(), Instant.now(clock)));
        notifications.send(job.getClientId(), "Novo candidato",
                PersonRef.from(professional).name() + " se candidatou a " + job.getTitle());

        return application;
    }

    /** Chooses an applicant and creates the Pix; the job stays open until it is paid. */
    @Transactional
    public HireResponse hire(UUID clientId, UUID jobId, UUID applicationId) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode contratar");
        }
        userService.requireActive(clientId);
        if (job.getStatus() != JobStatus.OPEN) {
            throw ApiException.conflict("Este pedido não está mais aberto");
        }
        JobApplication chosen = applications.findById(applicationId)
                .filter(application -> application.getJobId().equals(jobId))
                .orElseThrow(() -> ApiException.notFound("Candidatura não encontrada"));
        if (!userService.canUseApp(userService.get(chosen.getProfessionalId()))) {
            throw ApiException.forbidden("Este profissional não pode ser contratado no momento");
        }

        return HireResponse.from(paymentService.createCharge(job, applicationId));
    }

    /** The Pix was paid: hires the chosen applicant, turns the others down and tells everyone. */
    @EventListener
    @Transactional
    public void completeHiring(PaymentReceived payment) {
        Job job = jobService.get(payment.jobId());
        for (JobApplication application : applications.findByJobIdOrderByCreatedAt(job.getId())) {
            UUID professionalId = application.getProfessionalId();
            if (application.getId().equals(payment.applicationId())) {
                application.accept();
                jobService.hire(job, professionalId);
                notifications.send(professionalId, "Você foi contratado", job.getTitle());
            } else {
                application.reject();
                notifications.send(professionalId, "Pedido preenchido",
                        "Outro profissional foi escolhido para " + job.getTitle());
            }
        }
    }

    /** Who applied to the job, in order of arrival; only for the client who posted it. */
    @Transactional(readOnly = true)
    public List<ApplicantView> listForJob(UUID clientId, UUID jobId) {
        Job job = jobService.get(jobId);
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode ver os candidatos");
        }
        List<JobApplication> found = applications.findByJobIdOrderByCreatedAt(jobId);
        List<UUID> professionalIds = found.stream().map(JobApplication::getProfessionalId).toList();
        Map<UUID, User> professionals = userService.listByIds(professionalIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        Map<UUID, ProfessionalProfile> profileById = profiles.listFor(professionalIds).stream()
                .collect(Collectors.toMap(ProfessionalProfile::getUserId, Function.identity()));
        Map<UUID, String> firstMessages = messageService.firstMessages(
                found.stream().map(JobApplication::getConversationId).toList());

        return found.stream()
                .map(application -> applicantView(application, job,
                        professionals.get(application.getProfessionalId()),
                        profileById.get(application.getProfessionalId()),
                        firstMessages.get(application.getConversationId())))
                .toList();
    }

    /** The jobs this professional applied to, newest application first. */
    @Transactional(readOnly = true)
    public List<MyApplicationView> mine(UUID professionalId) {
        List<JobApplication> found = applications.findByProfessionalIdOrderByCreatedAtDesc(professionalId);
        Map<UUID, Job> jobs = jobService.listByIds(found.stream().map(JobApplication::getJobId).toList()).stream()
                .collect(Collectors.toMap(Job::getId, Function.identity()));

        return found.stream()
                .map(application -> new MyApplicationView(application.getId(), application.getStatus(),
                        JobSummary.from(jobs.get(application.getJobId())), application.getConversationId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<JobApplication> find(UUID jobId, UUID professionalId) {
        return applications.findByJobIdAndProfessionalId(jobId, professionalId);
    }

    @Transactional(readOnly = true)
    public int countFor(UUID jobId) {
        return applications.countByJobId(jobId);
    }

    /** The ratings stay empty until the reviews task (13). */
    private static ApplicantView applicantView(JobApplication application, Job job, User professional,
                                               ProfessionalProfile profile, String firstMessage) {
        double meters = GeoDistance.meters(profile.getLat(), profile.getLng(), job.getLat(), job.getLng());

        return new ApplicantView(application.getId(), application.getStatus(),
                new ApplicantView.Professional(professional.getId(), PersonRef.from(professional).name(),
                        professional.getAddress().getNeighborhood()),
                RatingSummary.none(),
                BigDecimal.valueOf(meters / 1000).setScale(1, RoundingMode.HALF_UP),
                profile.skillNames(), firstMessage, application.getConversationId());
    }
}
