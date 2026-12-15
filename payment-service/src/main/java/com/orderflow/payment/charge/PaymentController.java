package com.orderflow.payment.charge;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PaymentController {

    private final PaymentRepository payments;

    public PaymentController(PaymentRepository payments) {
        this.payments = payments;
    }

    @GetMapping("/payments")
    public List<Payment> payments() {
        return payments.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
