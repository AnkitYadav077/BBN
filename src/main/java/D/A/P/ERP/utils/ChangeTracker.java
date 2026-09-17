package D.A.P.ERP.utils;

import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Finds which fields a PATCH request will change, for logging. Only field names are returned, never values,
 * so personal data does not end up in logs.
 */
public final class ChangeTracker {

    private ChangeTracker() {
    }

    /**
     * Call before the request is applied to the entity.
     *
     * @return names of non-null request fields whose value differs from the entity's current value
     */
    public static List<String> changedFields(Record request, Object entity) {
        BeanWrapper current = PropertyAccessorFactory.forBeanPropertyAccess(entity);
        List<String> changed = new ArrayList<>();

        for (RecordComponent component : request.getClass().getRecordComponents()) {
            Object newValue = readComponent(request, component);
            String name = component.getName();

            if (newValue != null && current.isReadableProperty(name)
                    && !Objects.equals(newValue, current.getPropertyValue(name))) {
                changed.add(name);
            }
        }
        return changed;
    }

    private static Object readComponent(Record request, RecordComponent component) {
        try {
            return component.getAccessor().invoke(request);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot read field " + component.getName(), e);
        }
    }
}
