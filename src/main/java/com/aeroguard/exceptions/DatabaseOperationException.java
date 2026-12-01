package com.aeroguard.exceptions;

/**
 * Thrown when JDBC connectivity, schema initialization, or SQL CRUD operations fail.
 */
public class DatabaseOperationException extends AeroGuardException {

    private final String sqlState;
    private final int vendorCode;

    public DatabaseOperationException(String message) {
        super(message);
        this.sqlState = null;
        this.vendorCode = 0;
    }

    public DatabaseOperationException(String message, Throwable cause) {
        super(message, cause);
        if (cause instanceof java.sql.SQLException sqlEx) {
            this.sqlState = sqlEx.getSQLState();
            this.vendorCode = sqlEx.getErrorCode();
        } else {
            this.sqlState = null;
            this.vendorCode = 0;
        }
    }

    public String getSqlState() {
        return sqlState;
    }

    public int getVendorCode() {
        return vendorCode;
    }

    public boolean isDuplicateKeyError() {
        return vendorCode == 1062 || "23000".equals(sqlState);
    }
}
