package br.com.bicoja.payments;

import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.users.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {

    private static final Logger log = LoggerFactory.getLogger(WalletService.class);
    private static final BigDecimal EMPTY = new BigDecimal("0.00");

    private final WalletEntryRepository entries;
    private final UserService userService;
    private final Clock clock;

    public WalletService(WalletEntryRepository entries, UserService userService, Clock clock) {
        this.entries = entries;
        this.userService = userService;
        this.clock = clock;
    }

    /** Adds what a job paid to this person. */
    @Transactional
    public void credit(UUID userId, BigDecimal amount, UUID jobId, WalletEntryType type) {
        entries.save(WalletEntry.credit(userId, jobId, type, amount, Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public BigDecimal balance(UUID userId) {
        return entries.sumByUserId(userId).orElse(EMPTY);
    }

    /** What moved in the wallet, newest first. */
    @Transactional(readOnly = true)
    public List<WalletEntry> entries(UUID userId) {
        return entries.findByUserIdOrderByCreatedAtDesc(userId);
    }

    /** Sends part of the balance by a simulated Pix. */
    @Transactional
    public void withdraw(UUID userId, BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw ApiException.unprocessable("Informe um valor maior que zero");
        }
        // Two withdrawals at the same time must not spend the same balance.
        userService.lock(userId);
        if (amount.compareTo(balance(userId)) > 0) {
            throw ApiException.unprocessable("Saldo insuficiente");
        }
        entries.save(WalletEntry.withdrawal(userId, amount, Instant.now(clock)));
        log.info("Simulated Pix withdrawal of {} to {}", amount, userId);
    }
}
