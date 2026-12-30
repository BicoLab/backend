package br.com.bicoja.jobs;

import br.com.bicoja.jobs.dto.CancellationResult;
import br.com.bicoja.jobs.dto.CreateJobRequest;
import br.com.bicoja.jobs.dto.JobDetail;
import br.com.bicoja.jobs.dto.JobSummary;
import br.com.bicoja.jobs.dto.NearbyJobResponse;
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
@RequestMapping("/api/jobs")
public class JobController {

    private final JobService jobService;
    private final JobDetailAssembler detailAssembler;
    private final JobCompletionService completionService;

    public JobController(JobService jobService, JobDetailAssembler detailAssembler,
                         JobCompletionService completionService) {
        this.jobService = jobService;
        this.detailAssembler = detailAssembler;
        this.completionService = completionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JobDetail create(@Valid @RequestBody CreateJobRequest request) {
        UUID clientId = CurrentUser.id();

        return detailAssembler.assemble(jobService.create(clientId, request), clientId);
    }

    @GetMapping("/mine")
    public List<JobSummary> mine() {
        return jobService.mine(CurrentUser.id()).stream().map(JobSummary::from).toList();
    }

    @GetMapping("/nearby")
    public List<NearbyJobResponse> nearby() {
        return jobService.nearby(CurrentUser.id()).stream().map(NearbyJobResponse::from).toList();
    }

    @GetMapping("/{id}")
    public JobDetail get(@PathVariable UUID id) {
        UUID userId = CurrentUser.id();

        return detailAssembler.assemble(jobService.getVisibleTo(userId, id), userId);
    }

    /** Only open jobs for now; the refund of hired jobs comes with task 11. */
    @PostMapping("/{id}/cancel")
    public CancellationResult cancel(@PathVariable UUID id) {
        jobService.cancelOpen(CurrentUser.id(), id);

        return CancellationResult.nothingPaid();
    }

    @PostMapping("/{id}/finish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void finish(@PathVariable UUID id) {
        completionService.finish(CurrentUser.id(), id);
    }

    @PostMapping("/{id}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@PathVariable UUID id) {
        completionService.confirm(CurrentUser.id(), id);
    }
}
