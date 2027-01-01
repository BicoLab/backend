package br.com.bicoja.jobs;

import br.com.bicoja.applications.ApplicationService;
import br.com.bicoja.applications.dto.ApplicationRef;
import br.com.bicoja.checkin.CheckinService;
import br.com.bicoja.checkin.dto.CheckinView;
import br.com.bicoja.disputes.DisputeService;
import br.com.bicoja.disputes.dto.DisputeView;
import br.com.bicoja.jobs.dto.JobDetail;
import br.com.bicoja.jobs.dto.PersonRef;
import br.com.bicoja.payments.PaymentService;
import br.com.bicoja.payments.dto.PaymentView;
import br.com.bicoja.users.User;
import br.com.bicoja.users.UserService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Builds the detail screen of a job, showing each person only what they may see. */
@Component
public class JobDetailAssembler {

    private final UserService userService;
    private final ApplicationService applicationService;
    private final PaymentService paymentService;
    private final CheckinService checkinService;
    private final DisputeService disputeService;

    public JobDetailAssembler(UserService userService, ApplicationService applicationService,
                              PaymentService paymentService, CheckinService checkinService,
                              DisputeService disputeService) {
        this.userService = userService;
        this.applicationService = applicationService;
        this.paymentService = paymentService;
        this.checkinService = checkinService;
        this.disputeService = disputeService;
    }

    public JobDetail assemble(Job job, UUID viewerId) {
        JobRole role = job.roleOf(viewerId);
        User client = userService.get(job.getClientId());
        User hired = job.getHiredProfessionalId() == null ? null : userService.get(job.getHiredProfessionalId());
        boolean unlocked = job.getStatus().contactUnlocked();
        boolean seesExactPlace = role == JobRole.CLIENT || role == JobRole.PROFESSIONAL && unlocked;
        User counterpart = switch (role) {
            case CLIENT -> hired;
            case PROFESSIONAL -> client;
            case VIEWER -> null;
        };
        PaymentView payment = role == JobRole.CLIENT
                ? paymentService.findLatest(job.getId()).map(PaymentView::from).orElse(null)
                : null;
        CheckinView checkin = role == JobRole.VIEWER
                ? null
                : checkinService.findLatest(job.getId()).map(CheckinView::from).orElse(null);
        DisputeView dispute = role == JobRole.VIEWER
                ? null
                : disputeService.findByJob(job.getId()).map(DisputeView::from).orElse(null);

        return JobDetail.of(job, role,
                seesExactPlace,
                PersonRef.from(client),
                hired == null ? null : PersonRef.from(hired),
                unlocked && counterpart != null ? counterpart.getPhone() : null,
                applicationService.find(job.getId(), viewerId).map(ApplicationRef::from).orElse(null),
                payment,
                checkin,
                dispute,
                applicationService.countFor(job.getId()));
    }
}
