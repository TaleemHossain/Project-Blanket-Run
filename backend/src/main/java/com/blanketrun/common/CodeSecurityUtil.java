package com.blanketrun.common;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class CodeSecurityUtil {

    private final SecureRandom secureRandom = new SecureRandom();
    private final PasswordEncoder passwordEncoder;

    public CodeSecurityUtil(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    public String generateSixDigitCode() {
        int code = 100000 + secureRandom.nextInt(900000);
        return String.valueOf(code);
    }

    public String hashCode(String rawCode) {
        return passwordEncoder.encode(rawCode);
    }

    public boolean matches(String rawCode, String hashedCode) {
        return rawCode != null && hashedCode != null && passwordEncoder.matches(rawCode, hashedCode);
    }
}
