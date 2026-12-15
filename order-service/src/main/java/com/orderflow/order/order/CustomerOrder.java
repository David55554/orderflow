package com.orderflow.order.order;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
public class CustomerOrder {

    @Id
    private String id;
    private String sku;
    private int quantity;
    private String customerEmail;
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    private String reason;
    private Instant createdAt;
    private Instant updatedAt;

    protected CustomerOrder() {
    }

    public CustomerOrder(String id, String sku, int quantity, String customerEmail) {
        this.id = id;
        this.sku = sku;
        this.quantity = quantity;
        this.customerEmail = customerEmail;
        this.status = OrderStatus.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public void moveTo(OrderStatus next, String reason) {
        this.status = next;
        this.reason = reason;
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getSku() { return sku; }
    public int getQuantity() { return quantity; }
    public String getCustomerEmail() { return customerEmail; }
    public OrderStatus getStatus() { return status; }
    public String getReason() { return reason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
