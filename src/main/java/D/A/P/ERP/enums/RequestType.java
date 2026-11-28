package D.A.P.ERP.enums;

public enum RequestType {
    // a new order; approving it creates the rent order
    CREATE,
    // a change to an approved order; approving it rewrites that order to match the request
    UPDATE
}
