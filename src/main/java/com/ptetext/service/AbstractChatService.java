package com.ptetext.service;

public abstract class AbstractChatService {

    protected final AuditLogger audit;

    protected AbstractChatService(AuditLogger audit) {
        this.audit = audit;
    }

    protected void fail(String message) {
        throw new IllegalArgumentException(message);
    }

    protected void logAudit(int userId, String action, String details) {
        audit.log(userId, action, details);
    }
}
