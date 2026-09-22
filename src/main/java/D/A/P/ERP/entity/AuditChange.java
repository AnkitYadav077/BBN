package D.A.P.ERP.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One field that changed in an update. Long values are cut to fit the column.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class AuditChange {

    private static final int MAX_VALUE_LENGTH = 500;

    @Column(name = "field_name", nullable = false, length = 100)
    private String fieldName;

    @Column(name = "old_value", length = MAX_VALUE_LENGTH)
    private String oldValue;

    @Column(name = "new_value", length = MAX_VALUE_LENGTH)
    private String newValue;

    public AuditChange(String fieldName, Object oldValue, Object newValue) {
        this.fieldName = fieldName;
        this.oldValue = asText(oldValue);
        this.newValue = asText(newValue);
    }

    private static String asText(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.length() <= MAX_VALUE_LENGTH ? text : text.substring(0, MAX_VALUE_LENGTH);
    }
}
