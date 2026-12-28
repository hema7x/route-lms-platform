package com.route.lms.auth.service;

import com.route.lms.auth.dto.AccessTokenResponse;
import com.route.lms.auth.dto.LoginRequest;
import com.route.lms.auth.dto.LoginResponse;
import com.route.lms.user.entity.User;
import com.route.lms.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final TokenService tokens;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        User user = users.findByEmail(authentication.getName()).orElseThrow();
        return new LoginResponse(tokens.issueAccessToken(user), tokens.issueRefreshToken(user),
                tokens.accessTokenSeconds());
    }

    @Transactional(readOnly = true)
    public AccessTokenResponse refresh(String refreshToken) {
        User user = tokens.userOfRefreshToken(refreshToken);
        return new AccessTokenResponse(tokens.issueAccessToken(user), tokens.accessTokenSeconds());
    }

    @Transactional
    public void logout(Long userId) {
        tokens.revokeRefreshTokens(userId);
    }
}
