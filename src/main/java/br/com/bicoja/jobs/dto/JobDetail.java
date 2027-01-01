package br.com.bicoja.jobs.dto;

import br.com.bicoja.applications.dto.ApplicationRef;
import br.com.bicoja.checkin.dto.CheckinView;
import br.com.bicoja.disputes.dto.DisputeView;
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

        /** True when lat and lng are rounded to about 1 km, for who may not know the exact place. */
        boolean locationApproximate,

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

        /** The latest arrival attempt, only for the two sides; null before the first one. */
        CheckinView checkin,

        /** Only for the two sides; null when the client did not dispute the job. */
        DisputeView dispute,

        int applicantsCount) {

    public static JobDetail of(Job job, JobRole myRole, boolean seesExactPlace, PersonRef client,
                               PersonRef hiredProfessional, String counterpartPhone,
                               ApplicationRef myApplication, PaymentView payment, CheckinView checkin,
                               DisputeView dispute, int applicantsCount) {
        return new JobDetail(JobSummary.from(job), job.getDescription(), job.getTasks(),
                seesExactPlace ? job.getLat() : approximate(job.getLat()),
                seesExactPlace ? job.getLng() : approximate(job.getLng()),
                !seesExactPlace, seesExactPlace ? job.getAddressText() : null, client, hiredProfessional,
                counterpartPhone, myRole, myApplication, payment, checkin, dispute, applicantsCount);
    }

    private static double approximate(double coordinate) {
        return Math.round(coordinate * 100) / 100.0;
    }
}
