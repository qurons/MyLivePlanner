package uz.mylive.planner.admin.security;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Admin roles and what each may do. The mapping lives in code (reviewed with the code) and the
 * role codes in {@code admin_roles}; a session's permissions are read from the admin's current
 * role on every request, so a role change or deactivation applies at once.
 */
public final class AdminPermissions {

    public enum Permission {
        DASHBOARD_READ, USERS_READ, USERS_BLOCK, USERS_PREMIUM, BILLING_READ,
        AI_READ, AI_PROMPTS_WRITE, FLAGS_READ, FLAGS_WRITE, AUDIT_READ,
        TICKETS_READ, TICKETS_WRITE, ADMINS_MANAGE;

        public String authority() {
            return "PERM_" + name();
        }
    }

    public record RoleDef(String code, String name, Set<Permission> permissions) {}

    public static final String SUPER_ADMIN = "SUPER_ADMIN";

    public static final Map<String, RoleDef> ROLES;

    static {
        Map<String, RoleDef> m = new LinkedHashMap<>();
        m.put(SUPER_ADMIN, new RoleDef(SUPER_ADMIN, "Super Admin", EnumSet.allOf(Permission.class)));
        m.put("SUPPORT", new RoleDef("SUPPORT", "Support", EnumSet.of(Permission.DASHBOARD_READ,
                Permission.USERS_READ, Permission.USERS_BLOCK, Permission.TICKETS_READ, Permission.TICKETS_WRITE)));
        m.put("BILLING", new RoleDef("BILLING", "Billing", EnumSet.of(Permission.DASHBOARD_READ,
                Permission.USERS_READ, Permission.USERS_PREMIUM, Permission.BILLING_READ)));
        m.put("CONTENT", new RoleDef("CONTENT", "AI & content", EnumSet.of(Permission.DASHBOARD_READ,
                Permission.AI_READ, Permission.AI_PROMPTS_WRITE, Permission.FLAGS_READ)));
        m.put("ANALYST", new RoleDef("ANALYST", "Analyst (read-only)", EnumSet.of(Permission.DASHBOARD_READ,
                Permission.AI_READ, Permission.BILLING_READ, Permission.FLAGS_READ, Permission.AUDIT_READ)));
        ROLES = Map.copyOf(m);
    }

    public static Set<Permission> of(String roleCode) {
        RoleDef def = roleCode == null ? null : ROLES.get(roleCode);
        return def == null ? Set.of() : def.permissions();
    }

    private AdminPermissions() {}
}
