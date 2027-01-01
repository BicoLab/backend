package br.com.bicoja.disputes;

import br.com.bicoja.disputes.dto.DisputeRequest;
import br.com.bicoja.disputes.dto.DisputeResponseRequest;
import br.com.bicoja.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/jobs/{id}/dispute")
public class DisputeController {

    private final DisputeService disputeService;

    public DisputeController(DisputeService disputeService) {
        this.disputeService = disputeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void open(@PathVariable UUID id, @Valid @RequestBody DisputeRequest request) {
        disputeService.open(CurrentUser.id(), id, request.reason(), request.description());
    }

    @PostMapping("/response")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void respond(@PathVariable UUID id, @Valid @RequestBody DisputeResponseRequest request) {
        disputeService.respond(CurrentUser.id(), id, request.text());
    }
}
