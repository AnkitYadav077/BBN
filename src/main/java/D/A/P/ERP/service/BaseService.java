package D.A.P.ERP.service;

import D.A.P.ERP.entity.AuditChange;
import D.A.P.ERP.entity.UserMaster;
import D.A.P.ERP.entity.core.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

public abstract class BaseService {

    /**
     * Logged-in user from the SecurityContext, used for auditing (createdBy / lastModifiedBy).
     * Returns null when there is no logged-in user, e.g. for public APIs or startup tasks.
     */
    public static UserMaster getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser currentUser) {
            return currentUser.getUser();
        }
        return null;
    }

    /**
     * Trims a name and collapses inner runs of whitespace: "  red   wine " -> "red wine".
     * Null stays null, so it can be used on the optional fields of a PATCH.
     */
    protected static String normalize(String value) {
        return value == null ? null : value.trim().replaceAll("\\s+", " ");
    }

    /**
     * Looks a link up by uid, or returns null when no uid was sent.
     */
    protected static <T> T findOrNull(String uid, Function<String, T> lookup) {
        return uid == null ? null : lookup.apply(uid);
    }

    /**
     * Applies one field of a PATCH and records it for the audit log when it really changes.
     * A null new value means the field was not sent. Numbers are compared by value, so 4.0 and
     * 4.000 are the same and do not show up as a change.
     */
    protected static <T> void applyValue(String fieldName, T newValue, T current, Consumer<T> setter,
                                         List<AuditChange> changes) {
        if (newValue == null || sameValue(newValue, current)) {
            return;
        }
        changes.add(new AuditChange(fieldName, current, newValue));
        setter.accept(newValue);
    }

    private static boolean sameValue(Object a, Object b) {
        if (a instanceof BigDecimal x && b instanceof BigDecimal y) {
            return x.compareTo(y) == 0;
        }
        return Objects.equals(a, b);
    }

    /**
     * Swaps a link chosen by uid during a PATCH, and records the change by name for the audit log.
     * A null uid means the field was not sent, so the link is left as it is; sending the uid the
     * entity already points at is not a change either.
     */
    protected static <T> void applyLink(String fieldName, String newUid, T current,
                                        Function<T, String> uidOf, Function<T, String> nameOf,
                                        Function<String, T> lookup, Consumer<T> setter,
                                        List<AuditChange> changes) {
        if (newUid == null || newUid.equals(current == null ? null : uidOf.apply(current))) {
            return;
        }
        T replacement = lookup.apply(newUid);
        changes.add(new AuditChange(fieldName, current == null ? null : nameOf.apply(current),
                nameOf.apply(replacement)));
        setter.accept(replacement);
    }
}
