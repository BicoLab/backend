package br.com.bicoja.users.dto;

import br.com.bicoja.users.User;
import br.com.bicoja.users.UserStatus;

import java.util.UUID;

public record MeResponse(
        UUID id,

        String name,

        String email,

        String phone,

        UserStatus status,

        String rejectionReason,

        boolean canUseApp,

        boolean canWork,

        boolean admin) {

    public static MeResponse of(User user, boolean canUseApp, boolean canWork) {
        return new MeResponse(user.getId(), user.getName(), user.getEmail(), user.getPhone(),
                user.getStatus(), user.getRejectionReason(), canUseApp, canWork, user.isAdmin());
    }
}
