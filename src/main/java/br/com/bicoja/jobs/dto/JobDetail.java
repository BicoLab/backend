package br.com.bicoja.jobs.dto;

import br.com.bicoja.applications.dto.ApplicationRef;
import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobRole;
import br.com.bicoja.payments.dto.PaymentView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.util.List;

public record JobDetail(
        @JsonUnwrapped
        JobSummary summary,

        String description,

        List<String> tasks,

        double lat,

        double lng,

        /** Null for a professional who was not hired. */
        String addressText,

        PersonRef client,

        PersonRef hiredProfessional,

        /** The other side's phone, only after the payment. */
        String counterpartPhone,

        JobRole myRole,

        /** Null when the person did not apply to this job. */
        ApplicationRef myApplication,

        /** The latest charge, only for the client; null while nobody was chosen. */
        PaymentView payment,

        /** Always null until check-ins exist (task 9). */
        Object checkin,

        /** Always null until disputes exist (task 12). */
        Object dispute,

        int applicantsCount) {

    public static JobDetail of(Job job, JobRole myRole, String addressText, PersonRef client,
                               PersonRef hiredProfessional, String counterpartPhone,
                               ApplicationRef myApplication, PaymentView payment, int applicantsCount) {
        return new JobDetail(JobSummary.from(job), job.getDescription(), job.getTasks(), job.getLat(), job.getLng(),
                addressText, client, hiredProfessional, counterpartPhone, myRole, myApplication, payment, null, null,
                applicantsCount);
    }
}
