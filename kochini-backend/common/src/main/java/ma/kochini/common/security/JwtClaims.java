package ma.kochini.common.security;

/** Claim names and fixed values shared by the token issuer (identity-service) and every resource server. */
public final class JwtClaims {
    public static final String ROLE = "role";
    public static final String NAME = "name";
    public static final String EMAIL = "email";
    public static final String PLAN = "plan";
    public static final String ISSUER = "kochini-identity";
    public static final String AUDIENCE = "kochini-api";

    private JwtClaims() {}
}
