package br.com.bicoja.users;

import br.com.bicoja.shared.security.CurrentUser;
import br.com.bicoja.users.dto.MeResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserService userService;

    public MeController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public MeResponse me() {
        User user = userService.get(CurrentUser.id());

        return MeResponse.of(user, userService.canUseApp(user), false);
    }
}
