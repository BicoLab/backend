package br.com.bicoja.users.dto;

import java.math.BigDecimal;

/** Average and counts of a person's reviews; empty until the reviews task (13) exists. */
public record RatingSummary(
        BigDecimal average,

        int count,

        int completedJobs) {

    public static RatingSummary none() {
        return new RatingSummary(null, 0, 0);
    }
}
