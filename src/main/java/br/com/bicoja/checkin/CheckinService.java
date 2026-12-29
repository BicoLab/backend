package br.com.bicoja.checkin;

import br.com.bicoja.files.FileStorage;
import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.jobs.JobService;
import br.com.bicoja.jobs.JobStatus;
import br.com.bicoja.notifications.NotificationSender;
import br.com.bicoja.shared.GeoDistance;
import br.com.bicoja.shared.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class CheckinService {

    private static final Duration OPENS_BEFORE_START = Duration.ofHours(1);
    private static final Duration PHOTO_REVIEW_TIME = Duration.ofMinutes(15);

    private final CheckinRepository checkins;
    private final CheckinPolicy policy;
    private final JobService jobService;
    private final FileStorage storage;
    private final NotificationSender notifications;
    private final Clock clock;

    public CheckinService(CheckinRepository checkins, CheckinPolicy policy, JobService jobService,
                          FileStorage storage, NotificationSender notifications, Clock clock) {
        this.checkins = checkins;
        this.policy = policy;
        this.jobService = jobService;
        this.storage = storage;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** Registers the arrival. A precise GPS near the job starts it; otherwise the client looks at a photo. */
    @Transactional
    public Checkin checkIn(UUID professionalId, UUID jobId, Double lat, Double lng, Double accuracyMeters,
                           MultipartFile photo) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(professionalId) != JobRole.PROFESSIONAL) {
            throw ApiException.forbidden("Só o profissional contratado pode registrar a chegada");
        }
        requireHired(job);
        Instant now = Instant.now(clock);
        requireInsideWindow(job, now);
        if (findLatest(jobId).filter(Checkin::photoPending).isPresent()) {
            throw ApiException.conflict("A foto de chegada já foi enviada. Aguarde a resposta do contratante.");
        }
        Double distance = distanceTo(job, lat, lng);

        return switch (policy.decide(distance, accuracyMeters)) {
            case AUTO_ACCEPT -> {
                jobService.transition(job, JobStatus.IN_PROGRESS);
                yield checkins.save(Checkin.byGps(jobId, lat, lng, distance, now));
            }
            case PHOTO_REQUIRED -> {
                if (photo == null || photo.isEmpty()) {
                    throw ApiException.unprocessable("Tire uma foto do local para registrar a chegada");
                }
                Checkin checkin = checkins.save(
                        Checkin.byPhoto(jobId, lat, lng, distance, storage.save(photo), now));
                notifications.send(job.getClientId(), "Confira a foto de chegada", job.getTitle());
                yield checkin;
            }
            case REFUSED -> throw ApiException.unprocessable("Você está a mais de 300 m do local do serviço");
        };
    }

    /** The client's answer to the photo. After a refusal the professional may send another one. */
    @Transactional
    public void reviewPhoto(UUID clientId, UUID jobId, boolean accept) {
        Job job = jobService.getForUpdate(jobId);
        if (job.roleOf(clientId) != JobRole.CLIENT) {
            throw ApiException.forbidden("Só quem publicou o pedido pode avaliar a foto de chegada");
        }
        requireHired(job);
        Checkin checkin = findLatest(jobId).filter(Checkin::photoPending)
                .orElseThrow(() -> ApiException.conflict("Não há foto de chegada aguardando resposta"));
        if (accept) {
            acceptPhoto(job, checkin);
            return;
        }
        if (!checkin.getCreatedAt().isAfter(reviewCutoff())) {
            throw ApiException.conflict("O prazo de 15 minutos para recusar a foto já terminou");
        }
        checkin.rejectPhoto();
        notifications.send(job.getHiredProfessionalId(), "Foto de chegada recusada",
                "Envie outra foto do local para " + job.getTitle());
    }

    /** Accepts the photos the client did not answer in time and returns how many there were. */
    @Transactional
    public int autoAcceptExpiredPhotos() {
        Instant cutoff = reviewCutoff();
        int accepted = 0;
        for (UUID jobId : checkins.findJobIdsWithPendingPhoto(cutoff)) {
            Job job = jobService.getForUpdate(jobId);
            // The client may have answered or canceled while this waited for the lock.
            Optional<Checkin> expired = findLatest(jobId)
                    .filter(checkin -> checkin.photoPending() && !checkin.getCreatedAt().isAfter(cutoff));
            if (job.getStatus() == JobStatus.HIRED && expired.isPresent()) {
                acceptPhoto(job, expired.get());
                accepted++;
            }
        }

        return accepted;
    }

    /** The most recent attempt, even if its photo was turned down. */
    @Transactional(readOnly = true)
    public Optional<Checkin> findLatest(UUID jobId) {
        return checkins.findFirstByJobIdOrderByCreatedAtDesc(jobId);
    }

    /** Whether the file is an arrival photo of a job this person is part of. */
    @Transactional(readOnly = true)
    public boolean canSeePhoto(UUID userId, String fileKey) {
        return checkins.findByPhotoFileKey(fileKey)
                .map(checkin -> jobService.get(checkin.getJobId()).roleOf(userId) != JobRole.VIEWER)
                .orElse(false);
    }

    private void acceptPhoto(Job job, Checkin checkin) {
        checkin.acceptPhoto();
        jobService.transition(job, JobStatus.IN_PROGRESS);
    }

    /** Photos sent at this moment or earlier have run out of time for an answer. */
    private Instant reviewCutoff() {
        return Instant.now(clock).minus(PHOTO_REVIEW_TIME);
    }

    private static void requireHired(Job job) {
        if (job.getStatus() != JobStatus.HIRED) {
            throw ApiException.conflict("Este pedido não está aguardando a chegada do profissional");
        }
    }

    private static void requireInsideWindow(Job job, Instant now) {
        if (now.isBefore(job.getStartsAt().minus(OPENS_BEFORE_START))) {
            throw ApiException.unprocessable("O registro de chegada abre 1 hora antes do início");
        }
        if (now.isAfter(job.getDeadlineAt())) {
            throw ApiException.unprocessable("O prazo deste serviço já terminou");
        }
    }

    /** Null when the phone sent no position. */
    private static Double distanceTo(Job job, Double lat, Double lng) {
        if (lat == null || lng == null) {
            return null;
        }
        // Written so that NaN is refused too.
        if (!(Math.abs(lat) <= 90 && Math.abs(lng) <= 180)) {
            throw ApiException.badRequest("Localização inválida");
        }

        return GeoDistance.meters(lat, lng, job.getLat(), job.getLng());
    }
}
