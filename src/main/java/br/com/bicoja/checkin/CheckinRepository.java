package br.com.bicoja.checkin;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CheckinRepository extends JpaRepository<Checkin, UUID> {

    Optional<Checkin> findFirstByJobIdOrderByCreatedAtDesc(UUID jobId);

    Optional<Checkin> findByPhotoFileKey(String photoFileKey);

    /** Only the ids, so each job can be locked before its check-in is read. */
    @Query("""
            select c.jobId from Checkin c, Job j
            where j.id = c.jobId
              and j.status = br.com.bicoja.jobs.JobStatus.HIRED
              and c.photoStatus = br.com.bicoja.checkin.PhotoStatus.PENDING
              and c.createdAt <= :sentUntil
            order by c.jobId
            """)
    List<UUID> findJobIdsWithPendingPhoto(@Param("sentUntil") Instant sentUntil);
}
