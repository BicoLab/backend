package br.com.bicoja.applications;

import br.com.bicoja.applications.dto.ApplicantView;
import br.com.bicoja.applications.dto.ApplicationRef;
import br.com.bicoja.applications.dto.ApplyRequest;
import br.com.bicoja.applications.dto.HireResponse;
import br.com.bicoja.applications.dto.MyApplicationView;
import br.com.bicoja.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping("/jobs/{id}/apply")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationRef apply(@PathVariable UUID id, @Valid @RequestBody(required = false) ApplyRequest request) {
        String firstMessage = request == null ? null : request.message();

        return ApplicationRef.from(applicationService.apply(CurrentUser.id(), id, firstMessage));
    }

    @GetMapping("/jobs/{id}/applications")
    public List<ApplicantView> listForJob(@PathVariable UUID id) {
        return applicationService.listForJob(CurrentUser.id(), id);
    }

    @PostMapping("/jobs/{id}/hire/{applicationId}")
    public HireResponse hire(@PathVariable UUID id, @PathVariable UUID applicationId) {
        return applicationService.hire(CurrentUser.id(), id, applicationId);
    }

    @GetMapping("/applications/mine")
    public List<MyApplicationView> mine() {
        return applicationService.mine(CurrentUser.id());
    }
}
