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

/**
 * Registration, login, refresh and logout.
 * <p>
 * Every method writes (a user or a refresh token), so the whole class is {@code @Transactional}.
 */
@Service
@Transactional
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final AccessTokenService accessTokenService;
    private final RefreshTokenService refreshTokenService;

    /**
     * Receives its dependencies from Spring.
     *
     * @param userRepository        where the users are stored
     * @param passwordEncoder       BCrypt, to hash the password at registration
     * @param authenticationManager checks username and password at login
     * @param accessTokenService    creates the access tokens
     * @param refreshTokenService   issues, rotates and revokes the refresh tokens
     */
    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       AccessTokenService accessTokenService, RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.accessTokenService = accessTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    /**
     * Creates a new user with the role {@code USER}.
     *
     * @param username the name used to log in
     * @param password the password in clear: only its BCrypt hash is saved
     * @return the new user
     * @throws UsernameTakenException if the username is already used
     */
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
            // two registrations with the same name at the same moment: both passed the check above,
            // the UNIQUE constraint of the database stops the second one
            throw new UsernameTakenException(username);
        }
    }

    /**
     * Checks username and password and gives the client a pair of tokens.
     *
     * @param username the username
     * @param password the password
     * @return a new access token and the first refresh token of a new family
     * @throws org.springframework.security.core.AuthenticationException if the credentials are wrong
     *         (the same exception for an unknown user and a wrong password)
     */
    public AuthTokens login(String username, String password) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        AppUser user = userRepository.findByUsername(authentication.getName()).orElseThrow();
        return tokens(user, refreshTokenService.issueNewFamily(user));
    }

    /**
     * Exchanges a refresh token for a new pair of tokens.
     * <p>
     * {@code noRollbackFor}: when a reused token is detected, {@link RefreshTokenService#rotate}
     * revokes the family and then throws. Without it, the exception would roll back
     * the transaction, revocation included: the thief would keep his tokens.
     * <p>
     * The role is read again from the database: a promotion applies at the next refresh.
     *
     * @param refreshToken the refresh token sent by the client
     * @return a new access token and a new refresh token of the same family
     * @throws InvalidRefreshTokenException if the token cannot be used
     */
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public AuthTokens refresh(String refreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(refreshToken);
        return tokens(rotation.user(), rotation.refreshToken());
    }

    /**
     * Revokes the refresh token and all the others of its family.
     * <p>
     * The access token still works until it expires (at most 15 minutes): it is stateless,
     * there is nothing on the server to cancel. The client throws it away.
     *
     * @param refreshToken the refresh token sent by the client
     */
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
