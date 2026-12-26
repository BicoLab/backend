package br.com.bicoja.jobs.dto;

import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A job in lists: only the neighborhood, never the full address. */
public record JobSummary(
        UUID id,

        String code,

        String title,

        CategoryResponse category,

        String neighborhood,

        Instant startsAt,

        Instant deadlineAt,

        BigDecimal price,

        JobStatus status) {

    public static JobSummary from(Job job) {
        return new JobSummary(job.getId(), job.getCode(), job.getTitle(), CategoryResponse.from(job.getCategory()),
                job.getNeighborhood(), job.getStartsAt(), job.getDeadlineAt(), job.getPrice(), job.getStatus());
    }
}
