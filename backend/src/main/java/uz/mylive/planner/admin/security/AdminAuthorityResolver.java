package uz.mylive.planner.admin.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import uz.mylive.planner.admin.domain.AdminUser;
import uz.mylive.planner.admin.infrastructure.AdminRoleRepository;
import uz.mylive.planner.admin.infrastructure.AdminUserRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builds an admin session's authorities on every request: the session flags from the token, plus
 * the permissions of the admin's current role. An inactive or deleted admin gets none.
 */
@Component
public class AdminAuthorityResolver implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AdminUserRepository adminRepo;
    private final AdminRoleRepository roleRepo;

    public AdminAuthorityResolver(AdminUserRepository adminRepo, AdminRoleRepository roleRepo) {
        this.adminRepo = adminRepo;
        this.roleRepo = roleRepo;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        AdminUser admin = parse(jwt.getSubject()) == null ? null
                : adminRepo.findById(parse(jwt.getSubject())).filter(AdminUser::isActive).orElse(null);
        if (admin != null) {
            List<String> flags = jwt.getClaimAsStringList("authorities");
            if (flags != null && flags.contains(AdminSessionTokens.AUTHORITY_ADMIN)) {
                authorities.add(new SimpleGrantedAuthority(AdminSessionTokens.AUTHORITY_ADMIN));
                if (flags.contains(AdminSessionTokens.AUTHORITY_MFA)) {
                    authorities.add(new SimpleGrantedAuthority(AdminSessionTokens.AUTHORITY_MFA));
                    String role = roleRepo.findById(admin.getRoleId()).map(r -> r.getCode()).orElse(null);
                    AdminPermissions.of(role).forEach(p -> authorities.add(new SimpleGrantedAuthority(p.authority())));
                }
            }
        }
        return new JwtAuthenticationToken(jwt, authorities, jwt.getSubject());
    }

    private static UUID parse(String s) {
        try {
            return s == null ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
