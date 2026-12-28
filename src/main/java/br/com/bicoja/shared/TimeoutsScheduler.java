package br.com.bicoja.shared;

import br.com.bicoja.payments.PaymentService;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Applies, once a minute, the rules that depend on time passing. */
@Component
@EnableScheduling
public class TimeoutsScheduler {

    private final PaymentService paymentService;

    public TimeoutsScheduler(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Scheduled(fixedDelay = 60_000)
    void expireCharges() {
        paymentService.expireCharges();
    }
}
