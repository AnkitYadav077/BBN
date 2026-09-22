package D.A.P.ERP.entity;

public enum AuditStatus {

    /**
     * Waiting for an admin to approve the change. Nothing writes this yet: it is here for the
     * approval flow, where an update or a delete will wait until an admin accepts it.
     */
    PENDING,

    /** The change was applied. Every entry written today is DONE. */
    DONE
}
