package br.com.bicoja.payments;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Plays the part of the bank in the demo; it must never exist in production. */
@RestController
@Profile("dev")
@RequestMapping("/api/dev/payments")
public class DevPaymentController {

    private final PaymentService paymentService;

    public DevPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/{id}/paid")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void paid(@PathVariable UUID id) {
        paymentService.markPaid(id);
    }
}
