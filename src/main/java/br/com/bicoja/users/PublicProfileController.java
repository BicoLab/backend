package br.com.bicoja.users;

import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.users.dto.PublicProfile;
import br.com.bicoja.users.dto.RatingSummary;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users/{id}/profile")
public class PublicProfileController {

    private final UserService userService;
    private final ProfessionalProfileService profiles;
    private final Clock clock;

    public PublicProfileController(UserService userService, ProfessionalProfileService profiles, Clock clock) {
        this.userService = userService;
        this.profiles = profiles;
        this.clock = clock;
    }

    @GetMapping
    public PublicProfile get(@PathVariable UUID id) {
        User user = userService.get(id);
        if (user.isAdmin()) {
            throw ApiException.notFound("Usuário não encontrado");
        }
        List<String> skills = profiles.find(id).map(ProfessionalProfile::skillNames).orElse(List.of());

        return new PublicProfile(user.getId(), user.getName(), user.getAddress().getNeighborhood(),
                YearMonth.from(user.getCreatedAt().atZone(clock.getZone())), skills,
                user.getLinkedinUser(), user.getInstagramUser(), RatingSummary.none(), RatingSummary.none());
    }
}
