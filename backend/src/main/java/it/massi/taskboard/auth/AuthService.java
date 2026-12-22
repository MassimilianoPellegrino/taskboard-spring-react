package it.massi.taskboard.auth;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.massi.taskboard.security.AccessTokenService;
import it.massi.taskboard.user.AppUser;
import it.massi.taskboard.user.Role;
import it.massi.taskboard.user.UserRepository;
import it.massi.taskboard.user.UserResponse;

@Service
@Transactional
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       AccessTokenService accessTokenService, RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    public UserResponse register(String username, String password) {
        if (userRepository.existsByUsername(username)) {
            throw new UsernameTakenException(username);
        }
        try {
            // saveAndFlush: the INSERT runs now, so a duplicate fails here and not at commit
            AppUser saved = userRepository.saveAndFlush(
                    new AppUser(username, passwordEncoder.encode(password), Role.USER));
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException e) {
            // two simultaneous registrations: both passed the check above, the UNIQUE constraint stops one
            throw new UsernameTakenException(username);
        }
    }

    /** An unknown user and a wrong password fail with the same exception. */
    public AuthTokens login(String username, String password) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        AppUser user = userRepository.findByUsername(authentication.getName()).orElseThrow();
        return tokens(user, refreshTokenService.issueNewFamily(user));
    }

    /**
     * {@code noRollbackFor}: when a reused token is detected, {@link RefreshTokenService#rotate} revokes
     * the family and then throws. Without it the exception would roll back the revocation too.
     * <p>
     * The role is read again from the database: a promotion applies at the next refresh.
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthTokens refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        return tokens(rotation.user(), rotation.refreshToken());
    }

    /** Revokes the whole family. The access token still works until it expires: it is stateless. */
    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private AuthTokens tokens(AppUser user, String refreshToken) {
        return new AuthTokens(
                accessTokenService.createToken(user),
                accessTokenService.expiration().toSeconds(),
                refreshToken);
    }
}
