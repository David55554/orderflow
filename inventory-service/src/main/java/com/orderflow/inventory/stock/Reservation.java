package com.orderflow.inventory.stock;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "reservations")
public class Reservation {

    public enum Status { RESERVED, RELEASED }

    @Id
    private String orderId;
    private String sku;
    private int quantity;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant updatedAt;

    protected Reservation() {
    }

    public Reservation(String orderId, String sku, int quantity) {
        this.orderId = orderId;
        this.sku = sku;
        this.quantity = quantity;
        this.status = Status.RESERVED;
        this.updatedAt = Instant.now();
    }

    public void release() {
        this.status = Status.RELEASED;
        this.updatedAt = Instant.now();
    }

    public String getOrderId() { return orderId; }
    public String getSku() { return sku; }
    public int getQuantity() { return quantity; }
    public Status getStatus() { return status; }
    public Instant getUpdatedAt() { return updatedAt; }
}
