package br.com.bicoja.shared;

import br.com.bicoja.checkin.CheckinService;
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

    public TimeoutsScheduler(PaymentService paymentService, CheckinService checkinService) {
        this.paymentService = paymentService;
        this.checkinService = checkinService;
    }

    @Scheduled(fixedDelay = 60_000)
    void expireCharges() {
        paymentService.expireCharges();
    }

    @Scheduled(fixedDelay = 60_000)
    void autoAcceptExpiredPhotos() {
        checkinService.autoAcceptExpiredPhotos();
    }
}
