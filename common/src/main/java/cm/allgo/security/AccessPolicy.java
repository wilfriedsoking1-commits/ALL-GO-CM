package cm.allgo.security;

/** Server-side policy helpers. Principals MUST come from validated server sessions. */
public final class AccessPolicy {
    private AccessPolicy() {}
    public enum Role { TRAVELER, AGENCY_MANAGER, PLATFORM_ADMIN }

    public static final class Principal {
        private final String userId;
        private final Role role;
        private final String agencyId;
        public Principal(String userId, Role role, String agencyId) {
            if (userId == null || userId.trim().isEmpty() || role == null)
                throw new IllegalArgumentException("User and role required");
            if (role == Role.AGENCY_MANAGER && (agencyId == null || agencyId.trim().isEmpty()))
                throw new IllegalArgumentException("Agency manager requires an agency");
            this.userId = userId;
            this.role = role;
            this.agencyId = agencyId;
        }
        public String getUserId() { return userId; }
        public Role getRole() { return role; }
        public String getAgencyId() { return agencyId; }
    }

    public static boolean canManageAgenciesAndRoles(Principal principal) {
        return principal != null && principal.role == Role.PLATFORM_ADMIN;
    }

    public static boolean canManageAgency(Principal principal, String agencyId) {
        if (principal == null || agencyId == null || agencyId.trim().isEmpty()) return false;
        return principal.role == Role.PLATFORM_ADMIN
            || (principal.role == Role.AGENCY_MANAGER && agencyId.equals(principal.agencyId));
    }

    public static boolean canReadBooking(Principal principal, String ownerId, String agencyId) {
        if (principal == null || ownerId == null || agencyId == null) return false;
        return ownerId.equals(principal.userId) || canManageAgency(principal, agencyId);
    }

    /** MVP: only the traveler cancels their booking. Staff cancellation requires a separate policy. */
    public static boolean canCancelOwnBooking(Principal principal, String ownerId) {
        return principal != null && ownerId != null && ownerId.equals(principal.userId);
    }
}
