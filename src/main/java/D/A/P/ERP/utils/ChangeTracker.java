package D.A.P.ERP.utils;

import D.A.P.ERP.entity.AuditChange;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Finds which fields a PATCH request will change. The field names go to the application log,
 * never the values, so personal data does not end up there; the values are kept only for the
 * audit log, which is readable by SUPER_ADMIN and ADMIN alone.
 */
public final class ChangeTracker {

    private ChangeTracker() {
    }

    /**
     * Call before the request is applied to the entity.
     *
     * @return one entry per non-null request field whose value differs from the entity's current value
     */
    public static List<AuditChange> changes(Record request, Object entity) {
        BeanWrapper current = PropertyAccessorFactory.forBeanPropertyAccess(entity);
        List<AuditChange> changes = new ArrayList<>();

        for (RecordComponent component : request.getClass().getRecordComponents()) {
            Object newValue = readComponent(request, component);
            String name = component.getName();

            if (newValue != null && current.isReadableProperty(name)) {
                Object oldValue = current.getPropertyValue(name);
                if (!Objects.equals(newValue, oldValue)) {
                    changes.add(new AuditChange(name, oldValue, newValue));
                }
            }
        }
        return changes;
    }

    /**
     * Field names only, for the application log.
     */
    public static List<String> fieldNames(List<AuditChange> changes) {
        return changes.stream().map(AuditChange::getFieldName).toList();
    }

    private static Object readComponent(Record request, RecordComponent component) {
        try {
            return component.getAccessor().invoke(request);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read field " + component.getName(), e);
        }
    }
}
