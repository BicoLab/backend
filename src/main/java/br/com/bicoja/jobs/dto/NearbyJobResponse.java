package br.com.bicoja.jobs.dto;

import br.com.bicoja.jobs.NearbyJob;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record NearbyJobResponse(
        JobSummary job,

        BigDecimal distanceKm) {

    public static NearbyJobResponse from(NearbyJob nearby) {
        return new NearbyJobResponse(JobSummary.from(nearby.job()),
                BigDecimal.valueOf(nearby.distanceKm()).setScale(1, RoundingMode.HALF_UP));
    }
}
