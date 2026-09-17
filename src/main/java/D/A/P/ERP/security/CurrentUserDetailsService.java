package D.A.P.ERP.security;

import D.A.P.ERP.entity.core.CurrentUser;
import D.A.P.ERP.repo.UserMasterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CurrentUserDetailsService implements UserDetailsService {

    private final UserMasterRepository userMasterRepository;

    @Override
    public CurrentUser loadUserByUsername(String loginId) {
        return userMasterRepository.findByLoginId(loginId)
                .map(CurrentUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("User not found with loginId: " + loginId));
    }
}
