package ma.kochini.identity.user;

import java.util.Locale;

/** Serialized lower-case in tokens and JSON ("user", "coach", "admin"), as the web client expects. */
public enum Role {
    USER, COACH, ADMIN;

    public String claim() {
        return name().toLowerCase(Locale.ROOT);
    }
}
