package br.com.bicoja.payments;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletEntryRepository extends JpaRepository<WalletEntry, UUID> {

    List<WalletEntry> findByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Empty when the wallet has no entries. */
    @Query("select sum(e.amount) from WalletEntry e where e.userId = :userId")
    Optional<BigDecimal> sumByUserId(@Param("userId") UUID userId);
}
