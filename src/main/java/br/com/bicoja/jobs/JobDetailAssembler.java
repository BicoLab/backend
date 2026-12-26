package br.com.bicoja.jobs;

import br.com.bicoja.jobs.dto.JobDetail;
import br.com.bicoja.jobs.dto.PersonRef;
import br.com.bicoja.users.User;
import br.com.bicoja.users.UserService;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Builds the detail screen of a job, showing each person only what they may see. */
@Component
public class JobDetailAssembler {

    private final UserService userService;

    public JobDetailAssembler(UserService userService) {
        this.userService = userService;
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

        return JobDetail.of(job, role,
                seesAddress ? job.getAddressText() : null,
                PersonRef.from(client),
                hired == null ? null : PersonRef.from(hired),
                unlocked && counterpart != null ? counterpart.getPhone() : null);
    }
}
