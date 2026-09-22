package D.A.P.ERP.entity;

public enum AuditStatus {

    /** Written before the change was committed. An entry left in this state means the change did not go through. */
    PENDING,

    /** The change was committed to the database. */
    DONE
}
