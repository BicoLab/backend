package br.com.bicoja.payments;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /** Only the id, so the job can be locked before the payment itself is read. */
    @Query("select p.jobId from Payment p where p.id = :paymentId")
    Optional<UUID> findJobId(@Param("paymentId") UUID paymentId);

    Optional<Payment> findByJobIdAndStatus(UUID jobId, PaymentStatus status);

    Optional<Payment> findFirstByJobIdOrderByCreatedAtDesc(UUID jobId);

    @Modifying
    @Query("""
            update Payment p set p.status = br.com.bicoja.payments.PaymentStatus.EXPIRED
            where p.status = br.com.bicoja.payments.PaymentStatus.AWAITING_PAYMENT and p.expiresAt <= :now
            """)
    int expireUntil(@Param("now") Instant now);
}
