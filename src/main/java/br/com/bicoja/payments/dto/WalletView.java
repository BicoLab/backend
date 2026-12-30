package br.com.bicoja.payments.dto;

import br.com.bicoja.payments.WalletEntry;
import br.com.bicoja.payments.WalletEntryType;
import br.com.bicoja.payments.WithdrawalStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record WalletView(
        BigDecimal balance,

        List<Entry> entries) {

    public static WalletView of(BigDecimal balance, List<WalletEntry> entries) {
        return new WalletView(balance, entries.stream().map(Entry::from).toList());
    }

    public record Entry(
            UUID id,

            WalletEntryType type,

            /** Negative in withdrawals. */
            BigDecimal amount,

            /** Null in withdrawals. */
            UUID jobId,

            /** Only in withdrawals. */
            WithdrawalStatus status,

            Instant at) {

        static Entry from(WalletEntry entry) {
            return new Entry(entry.getId(), entry.getType(), entry.getAmount(), entry.getJobId(), entry.getStatus(),
                    entry.getCreatedAt());
        }
    }
}
