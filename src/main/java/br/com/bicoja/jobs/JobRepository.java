package br.com.bicoja.jobs;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    @Query(value = "select 'S-' || nextval('job_code_seq')", nativeQuery = true)
    String nextCode();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from Job j where j.id = :id")
    Optional<Job> findForUpdate(@Param("id") UUID id);

    List<Job> findByClientIdOrderByCreatedAtDesc(UUID clientId);

    /** Only the ids, so each job can be locked before it is read. */
    @Query("""
            select j.id from Job j
            where j.status = br.com.bicoja.jobs.JobStatus.AWAITING_CONFIRMATION and j.finishedAt <= :finishedUntil
            order by j.id
            """)
    List<UUID> findIdsAwaitingConfirmation(@Param("finishedUntil") Instant finishedUntil);

    /** Open jobs that have not started yet and a professional can take, nearest first. {@code days} are DayOfWeek names, in Cuiabá time. */
    @Query(value = """
            select n.id as "id", n.distance as "distanceKm"
            from (select j.id, distance_km(:lat, :lng, j.lat, j.lng) as distance
                  from jobs j
                  where j.status = 'OPEN'
                    and j.starts_at > :now
                    and j.client_id <> :professionalId
                    and j.category_slug in (:categories)
                    and to_char(j.starts_at at time zone 'America/Cuiaba', 'FMDAY') in (:days)) n
            where n.distance <= :radiusKm
            order by n.distance
            """, nativeQuery = true)
    List<JobDistance> findNearby(@Param("professionalId") UUID professionalId,
                                 @Param("categories") Collection<String> categories,
                                 @Param("days") Collection<String> days,
                                 @Param("lat") double lat, @Param("lng") double lng,
                                 @Param("radiusKm") int radiusKm,
                                 @Param("now") Instant now);
}
