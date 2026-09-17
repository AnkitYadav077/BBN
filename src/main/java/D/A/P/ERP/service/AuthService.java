package D.A.P.ERP.service;

import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.logging.RequestLoggingFilter;
import D.A.P.ERP.mapper.UserMasterMapper;
import D.A.P.ERP.payload.request.LoginRequest;
import D.A.P.ERP.payload.response.LoginResponse;
import D.A.P.ERP.repo.UserMasterRepository;
import D.A.P.ERP.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService extends BaseService {

    private static final String TOKEN_TYPE = "Bearer";

    private final UserMasterRepository userMasterRepository;
    private final UserMasterMapper userMasterMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public LoginResponse login(LoginRequest request) {
        // same message for unknown login id and wrong password, so login ids cannot be guessed
        UserMaster user = userMasterRepository.findByLoginId(request.loginId())
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> {
                    // strip line breaks so a crafted login id cannot fake extra log lines
                    log.warn("Login failed: loginId={}", request.loginId().replaceAll("[\r\n]", "_"));
                    return new BadCredentialsException("Invalid login id or password");
                });

        RequestLoggingFilter.setUser(user.getLoginId());
        String token = jwtTokenProvider.generateToken(user);
        log.info("User logged in: uid={}, loginId={}", user.getUid(), user.getLoginId());

        return new LoginResponse(token, TOKEN_TYPE, jwtTokenProvider.getTokenValiditySeconds(),
                userMasterMapper.toResponse(user));
    }
}
