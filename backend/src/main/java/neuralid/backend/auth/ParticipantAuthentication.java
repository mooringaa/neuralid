package neuralid.backend.auth;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

// Geçerli cookie token'ından kurulan kimlik. Kimlik bilgisi (token) içinde tutulmaz.
public class ParticipantAuthentication extends AbstractAuthenticationToken {

    public static final String ROLE = "ROLE_PARTICIPANT";

    private final ParticipantPrincipal principal;

    public ParticipantAuthentication(ParticipantPrincipal principal) {
        super(List.of(new SimpleGrantedAuthority(ROLE)));
        this.principal = principal;
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public ParticipantPrincipal getPrincipal() {
        return principal;
    }
}
