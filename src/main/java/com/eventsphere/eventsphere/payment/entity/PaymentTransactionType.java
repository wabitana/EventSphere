package com.eventsphere.eventsphere.payment.entity;

/**
 * Audit ledger event types for payment interactions.
 */
public enum PaymentTransactionType {
    INITIALIZE,
    VERIFY,
    WEBHOOK,
    REFUND,
    RECONCILE
}
