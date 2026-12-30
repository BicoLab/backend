package br.com.bicoja.shared;

import br.com.bicoja.checkin.CheckinService;
import br.com.bicoja.jobs.JobCompletionService;
import br.com.bicoja.payments.PaymentService;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Applies, once a minute, the rules that depend on time passing. */
@Component
@EnableScheduling
public class TimeoutsScheduler {

    private final PaymentService paymentService;
    private final CheckinService checkinService;
    private final JobCompletionService completionService;

    public TimeoutsScheduler(PaymentService paymentService, CheckinService checkinService,
                             JobCompletionService completionService) {
        this.paymentService = paymentService;
        this.checkinService = checkinService;
        this.completionService = completionService;
    }

    @Scheduled(fixedDelay = 60_000)
    void expireCharges() {
        paymentService.expireCharges();
    }

    @Scheduled(fixedDelay = 60_000)
    void autoAcceptExpiredPhotos() {
        checkinService.autoAcceptExpiredPhotos();
    }

    @Scheduled(fixedDelay = 60_000)
    void autoConfirmExpired() {
        completionService.autoConfirmExpired();
    }
}
