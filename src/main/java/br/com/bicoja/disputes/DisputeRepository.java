package br.com.bicoja.disputes;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface DisputeRepository extends JpaRepository<Dispute, UUID> {

    @Query(value = "select nextval('dispute_code_seq')", nativeQuery = true)
    long nextCodeNumber();

    /** Only the id, so the job can be locked before the dispute itself is read. */
    @Query("select d.jobId from Dispute d where d.id = :disputeId")
    Optional<UUID> findJobId(@Param("disputeId") UUID disputeId);

    Optional<Dispute> findByJobId(UUID jobId);

    /** A null status is ignored. */
    @Query("select d from Dispute d where :status is null or d.status = :status")
    Page<Dispute> search(@Param("status") DisputeStatus status, Pageable pageable);
}
