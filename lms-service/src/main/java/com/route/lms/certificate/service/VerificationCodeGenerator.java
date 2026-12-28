package com.route.lms.certificate.service;

import com.route.lms.certificate.repository.CertificateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.stream.Collectors;

/** Generates codes of 8 random uppercase letters and digits that no certificate has yet. */
@Component
@RequiredArgsConstructor
public class VerificationCodeGenerator {

    private static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final int LENGTH = 8;

    private final CertificateRepository certificates;
    /** Not Random: its next values can be predicted, and so could the codes of other students. */
    private final SecureRandom random = new SecureRandom();

    public String generate() {
        String code;
        do {
            code = random.ints(LENGTH, 0, CHARACTERS.length())
                    .mapToObj(i -> String.valueOf(CHARACTERS.charAt(i)))
                    .collect(Collectors.joining());
        } while (certificates.existsByVerificationCode(code));
        return code;
    }
}
