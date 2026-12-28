package br.com.bicoja.jobs;

import br.com.bicoja.applications.ApplicationService;
import br.com.bicoja.applications.dto.ApplicationRef;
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

    public JobDetailAssembler(UserService userService, ApplicationService applicationService,
                              PaymentService paymentService) {
        this.userService = userService;
        this.applicationService = applicationService;
        this.paymentService = paymentService;
    }

    public JobDetail assemble(Job job, UUID viewerId) {
        JobRole role = job.roleOf(viewerId);
        User client = userService.get(job.getClientId());
        User hired = job.getHiredProfessionalId() == null ? null : userService.get(job.getHiredProfessionalId());
        boolean unlocked = job.getStatus().contactUnlocked();
        boolean seesAddress = role == JobRole.CLIENT || role == JobRole.PROFESSIONAL && unlocked;
        User counterpart = switch (role) {
            case CLIENT -> hired;
            case PROFESSIONAL -> client;
            case VIEWER -> null;
        };
        PaymentView payment = role == JobRole.CLIENT
                ? paymentService.findLatest(job.getId()).map(PaymentView::from).orElse(null)
                : null;

        return JobDetail.of(job, role,
                seesAddress ? job.getAddressText() : null,
                PersonRef.from(client),
                hired == null ? null : PersonRef.from(hired),
                unlocked && counterpart != null ? counterpart.getPhone() : null,
                applicationService.find(job.getId(), viewerId).map(ApplicationRef::from).orElse(null),
                payment,
                applicationService.countFor(job.getId()));
    }
}
