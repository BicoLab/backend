package br.com.bicoja.jobs;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface JobRepository extends JpaRepository<Job, UUID> {

    @Query(value = "select 'S-' || nextval('job_code_seq')", nativeQuery = true)
    String nextCode();

    List<Job> findByClientIdOrderByCreatedAtDesc(UUID clientId);

    /** Open jobs a professional can take, nearest first. {@code days} are DayOfWeek names, in Cuiabá time. */
    @Query(value = """
            select n.id as "id", n.distance as "distanceKm"
            from (select j.id, distance_km(:lat, :lng, j.lat, j.lng) as distance
                  from jobs j
                  where j.status = 'OPEN'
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
                                 @Param("radiusKm") int radiusKm);
}
