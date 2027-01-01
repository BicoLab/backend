package br.com.bicoja.admin;

import br.com.bicoja.admin.dto.AdminDisputeSummary;
import br.com.bicoja.admin.dto.DecideDisputeRequest;
import br.com.bicoja.disputes.Dispute;
import br.com.bicoja.disputes.DisputeService;
import br.com.bicoja.disputes.DisputeStatus;
import br.com.bicoja.jobs.Job;
import br.com.bicoja.jobs.JobService;
import br.com.bicoja.shared.PageResponse;
import br.com.bicoja.shared.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/disputes")
public class AdminDisputeController {

    private final DisputeService disputeService;
    private final JobService jobService;

    public AdminDisputeController(DisputeService disputeService, JobService jobService) {
        this.disputeService = disputeService;
        this.jobService = jobService;
    }

    @GetMapping
    public PageResponse<AdminDisputeSummary> list(@RequestParam(required = false) DisputeStatus status,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        Page<Dispute> found = disputeService.search(status, AdminPages.newestFirst(page, size));
        Map<UUID, Job> jobs = jobService.listByIds(found.map(Dispute::getJobId).getContent()).stream()
                .collect(Collectors.toMap(Job::getId, Function.identity()));

        return PageResponse.of(found, dispute -> AdminDisputeSummary.of(dispute, jobs.get(dispute.getJobId())));
    }

    @PostMapping("/{id}/decide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(@PathVariable UUID id, @Valid @RequestBody DecideDisputeRequest request) {
        disputeService.decide(CurrentUser.id(), id, request.decision(), request.note());
    }
}
