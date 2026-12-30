package br.com.bicoja.jobs;

import br.com.bicoja.jobs.dto.CreateJobRequest;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.shared.TimeConfig;
import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.users.ProfessionalProfile;
import br.com.bicoja.users.ProfessionalProfileService;
import br.com.bicoja.users.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class JobService {

    private final JobRepository jobs;
    private final CategoryService categoryService;
    private final UserService userService;
    private final ProfessionalProfileService profiles;
    private final NotificationSender notifications;
    private final Clock clock;

    public JobService(JobRepository jobs, CategoryService categoryService, UserService userService,
                      ProfessionalProfileService profiles, NotificationSender notifications, Clock clock) {
        this.jobs = jobs;
        this.categoryService = categoryService;
        this.userService = userService;
        this.profiles = profiles;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** Posts the job and tells the professionals it suits. */
    @Transactional
    public Job create(UUID clientId, CreateJobRequest request) {
        if (userService.requireActive(clientId).isAdmin()) {
            throw ApiException.forbidden("Contas de administrador não publicam pedidos");
        }
        Instant now = Instant.now(clock);
        if (!request.startsAt().isAfter(now)) {
            throw ApiException.badRequest("O início precisa ser no futuro");
        }
        if (!request.deadlineAt().isAfter(request.startsAt())) {
            throw ApiException.badRequest("O prazo precisa ser depois do início");
        }
        Category category = categoryService.require(Set.of(request.categorySlug())).getFirst();
        Job job = jobs.save(new Job(jobs.nextCode(), clientId, category, request, now));
        notifyMatchingProfessionals(job);

        return job;
    }

    @Transactional(readOnly = true)
    public Job get(UUID jobId) {
        return jobs.findById(jobId).orElseThrow(JobService::notFound);
    }

    /** Locks the job until the transaction ends, so two people never change it at the same time. */
    @Transactional
    public Job getForUpdate(UUID jobId) {
        return jobs.findForUpdate(jobId).orElseThrow(JobService::notFound);
    }

    /** Several jobs at once, for list screens. */
    @Transactional(readOnly = true)
    public List<Job> listByIds(Collection<UUID> jobIds) {
        return jobs.findAllById(jobIds);
    }

    /** Jobs finished at this moment or earlier that the client has not confirmed or disputed. */
    @Transactional(readOnly = true)
    public List<UUID> findIdsFinishedUntil(Instant finishedUntil) {
        return jobs.findIdsAwaitingConfirmation(finishedUntil);
    }

    /** The two sides always see the job; other professionals only while it is open. */
    @Transactional(readOnly = true)
    public Job getVisibleTo(UUID userId, UUID jobId) {
        Job job = get(jobId);
        if (job.roleOf(userId) == JobRole.VIEWER) {
            if (job.getStatus() != JobStatus.OPEN) {
                throw ApiException.forbidden("Você não tem acesso a este pedido");
            }
            userService.requireActive(userId);
            profiles.requireProfile(userId);
        }

        return job;
    }

    /** The jobs this person posted, newest first. */
    @Transactional(readOnly = true)
    public List<Job> mine(UUID clientId) {
        return jobs.findByClientIdOrderByCreatedAtDesc(clientId);
    }

    /** Open jobs, not started yet, that fit the professional's skills, radius and days, nearest first. */
    @Transactional(readOnly = true)
    public List<NearbyJob> nearby(UUID professionalId) {
        userService.requireActive(professionalId);
        ProfessionalProfile profile = profiles.requireProfile(professionalId);
        List<String> categories = profile.getSkills().stream().map(Category::getSlug).toList();
        List<String> days = profile.getAvailableDays().stream().map(DayOfWeek::name).toList();
        List<JobDistance> found = jobs.findNearby(professionalId, categories, days,
                profile.getLat(), profile.getLng(), profile.getRadiusKm(), Instant.now(clock));
        Map<UUID, Job> byId = jobs.findAllById(found.stream().map(JobDistance::getId).toList()).stream()
                .collect(Collectors.toMap(Job::getId, Function.identity()));

        return found.stream().map(row -> new NearbyJob(byId.get(row.getId()), row.getDistanceKm())).toList();
    }

    /** Cancels a job nobody was hired for yet, so there is nothing to refund. */
    @Transactional
    public void cancelOpen(UUID clientId, UUID jobId) {
        Job job = getForUpdate(jobId);
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode cancelar");
        }
        if (job.getStatus() != JobStatus.OPEN) {
            throw ApiException.conflict("Este pedido não está mais aberto");
        }
        transition(job, JobStatus.CANCELED);
    }

    /** Hires the professional once the payment is in. */
    @Transactional
    public void hire(Job job, UUID professionalId) {
        job.hire(professionalId, Instant.now(clock));
        jobs.save(job);
    }

    @Transactional
    public void transition(Job job, JobStatus to) {
        job.moveTo(to, Instant.now(clock));
        jobs.save(job);
    }

    private static ApiException notFound() {
        return ApiException.notFound("Pedido não encontrado");
    }

    private void notifyMatchingProfessionals(Job job) {
        DayOfWeek day = job.getStartsAt().atZone(TimeConfig.CUIABA).getDayOfWeek();
        String body = job.getTitle() + ", em " + job.getNeighborhood();
        profiles.findMatching(job.getCategory().getSlug(), day, job.getLat(), job.getLng()).stream()
                .filter(professionalId -> !professionalId.equals(job.getClientId()))
                .forEach(professionalId -> notifications.send(professionalId, "Novo pedido perto de você", body));
    }
}
