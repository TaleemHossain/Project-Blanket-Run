package com.blanketrun.auth;

public interface AccessTokenValidator {

    AuthenticatedUser parseAndValidate(String token);
}
