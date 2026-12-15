package com.orderflow.order.order;

public enum OrderStatus {
    /** Saved, waiting for stock and payment. */
    PENDING,
    /** Stock reserved and payment taken. */
    CONFIRMED,
    /** Not enough stock. Nothing was charged. */
    REJECTED,
    /** Payment failed. The reserved stock is released. */
    FAILED
}
