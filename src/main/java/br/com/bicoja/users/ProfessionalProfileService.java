package br.com.bicoja.users;

import br.com.bicoja.jobs.Category;
import br.com.bicoja.jobs.CategoryService;
import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.users.dto.ProfessionalProfileRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ProfessionalProfileService {

    private final ProfessionalProfileRepository profiles;
    private final UserService userService;
    private final CategoryService categoryService;

    public ProfessionalProfileService(ProfessionalProfileRepository profiles, UserService userService,
                                      CategoryService categoryService) {
        this.profiles = profiles;
        this.userService = userService;
        this.categoryService = categoryService;
    }

    /** Creates the profile the first time, which lets the account work. Allowed before the documents are sent. */
    @Transactional
    public ProfessionalProfile upsert(UUID userId, ProfessionalProfileRequest request) {
        if (userService.get(userId).isAdmin()) {
            throw ApiException.forbidden("Contas de administrador não trabalham pelo app");
        }
        List<Category> skills = categoryService.require(request.skills());
        ProfessionalProfile profile = find(userId).orElseGet(() -> new ProfessionalProfile(userId));
        profile.update(skills, request.radiusKm(), request.lat(), request.lng(), request.availableDays(),
                request.bio());

        return profiles.save(profile);
    }

    @Transactional(readOnly = true)
    public Optional<ProfessionalProfile> find(UUID userId) {
        return profiles.findById(userId);
    }

    /** The profiles of several users at once, for list screens; users without one are left out. */
    @Transactional(readOnly = true)
    public List<ProfessionalProfile> listFor(Collection<UUID> userIds) {
        return profiles.findAllById(userIds);
    }

    @Transactional(readOnly = true)
    public ProfessionalProfile requireProfile(UUID userId) {
        return find(userId).orElseThrow(
                () -> ApiException.forbidden("Complete seu perfil de profissional para se candidatar"));
    }

    @Transactional(readOnly = true)
    public boolean canWork(UUID userId) {
        return profiles.existsById(userId);
    }

    /** Ids of the active professionals who can take a service of this category, day and place. */
    @Transactional(readOnly = true)
    public List<UUID> findMatching(String categorySlug, DayOfWeek day, double lat, double lng) {
        return profiles.findMatching(categorySlug, day.name(), lat, lng);
    }
}
