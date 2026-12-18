package com.blanketrun.auth;

import java.security.Principal;

public record AuthenticatedUser(
        String userId,
        String email,
        String role
) implements Principal {

    @Override
    public String getName() {
        return userId;
    }
}
