package com.orderflow.notification.notify;

import java.time.Instant;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String orderId;
    private String customerEmail;
    private String message;
    private Instant sentAt;

    protected Notification() {
    }

    public Notification(String orderId, String customerEmail, String message) {
        this.orderId = orderId;
        this.customerEmail = customerEmail;
        this.message = message;
        this.sentAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getOrderId() { return orderId; }
    public String getCustomerEmail() { return customerEmail; }
    public String getMessage() { return message; }
    public Instant getSentAt() { return sentAt; }
}
