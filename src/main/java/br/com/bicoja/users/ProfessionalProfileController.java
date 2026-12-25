package br.com.bicoja.users;

import br.com.bicoja.shared.error.ApiException;
import br.com.bicoja.shared.security.CurrentUser;
import br.com.bicoja.users.dto.ProfessionalProfileRequest;
import br.com.bicoja.users.dto.ProfessionalProfileResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/professional-profile")
public class ProfessionalProfileController {

    private final ProfessionalProfileService profiles;

    public ProfessionalProfileController(ProfessionalProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    public ProfessionalProfileResponse get() {
        return profiles.find(CurrentUser.id())
                .map(ProfessionalProfileResponse::from)
                .orElseThrow(() -> ApiException.notFound("Você ainda não tem perfil de profissional"));
    }

    @PutMapping
    public ProfessionalProfileResponse put(@Valid @RequestBody ProfessionalProfileRequest request) {
        return ProfessionalProfileResponse.from(profiles.upsert(CurrentUser.id(), request));
    }
}
