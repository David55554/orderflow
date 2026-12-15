package com.orderflow.inventory.stock;

import java.math.BigDecimal;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Adds a few products the first time the service starts. */
@Component
public class StockSeeder implements ApplicationRunner {

    private final ProductRepository products;

    public StockSeeder(ProductRepository products) {
        this.products = products;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (products.count() == 0) {
            products.save(new Product("LAPTOP", "Laptop", new BigDecimal("900.00"), 5));
            products.save(new Product("HEADPHONES", "Headphones", new BigDecimal("120.00"), 10));
            products.save(new Product("KEYBOARD", "Keyboard", new BigDecimal("60.00"), 3));
        }
    }
}
