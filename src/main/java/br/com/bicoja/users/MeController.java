package br.com.bicoja.users;

import br.com.bicoja.shared.security.CurrentUser;
import br.com.bicoja.users.dto.MeResponse;
import br.com.bicoja.users.dto.SocialRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService userService;
    private final ProfessionalProfileService profiles;

    public MeController(UserService userService, ProfessionalProfileService profiles) {
        this.userService = userService;
        this.profiles = profiles;
    }

    @GetMapping
    public MeResponse me() {
        User user = userService.get(CurrentUser.id());

        return MeResponse.of(user, userService.canUseApp(user), profiles.canWork(user.getId()));
    }

    @PutMapping("/social")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateSocial(@RequestBody SocialRequest request) {
        userService.updateSocial(CurrentUser.id(), request.linkedin(), request.instagram());
    }
}
