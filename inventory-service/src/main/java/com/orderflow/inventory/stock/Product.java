package com.orderflow.inventory.stock;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "products")
public class Product {

    @Id
    private String sku;
    private String name;
    private BigDecimal price;
    /** Units that can still be ordered. Reserving takes units out; releasing puts them back. */
    private int available;

    protected Product() {
    }

    public Product(String sku, String name, BigDecimal price, int available) {
        this.sku = sku;
        this.name = name;
        this.price = price;
        this.available = available;
    }

    public void take(int quantity) {
        available -= quantity;
    }

    public void putBack(int quantity) {
        available += quantity;
    }

    public String getSku() { return sku; }
    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public int getAvailable() { return available; }
}
