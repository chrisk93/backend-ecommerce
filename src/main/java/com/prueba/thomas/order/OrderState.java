package com.prueba.thomas.order;

/**
 * Estados de una orden y sus transiciones permitidas:
 * PENDING → PAID | CANCELLED, PAID → SHIPPED | CANCELLED. SHIPPED y CANCELLED son finales.
 */
public enum OrderState {
    PENDING,
    PAID,
    SHIPPED,
    CANCELLED;

    public boolean canTransitionTo(OrderState target) {
        if (target == null) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == PAID || target == CANCELLED;
            case PAID -> target == SHIPPED || target == CANCELLED;
            case SHIPPED, CANCELLED -> false;
        };
    }
}
