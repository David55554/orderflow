package com.orderflow.inventory.stock;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StockController {

    private final ProductRepository products;
    private final ReservationRepository reservations;

    public StockController(ProductRepository products, ReservationRepository reservations) {
        this.products = products;
        this.reservations = reservations;
    }

    @GetMapping("/products")
    public List<Product> products() {
        return products.findAll(Sort.by("sku"));
    }

    @GetMapping("/reservations")
    public List<Reservation> reservations() {
        return reservations.findAll(Sort.by(Sort.Direction.DESC, "updatedAt"));
    }
}
