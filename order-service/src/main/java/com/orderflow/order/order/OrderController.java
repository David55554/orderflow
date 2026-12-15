package com.orderflow.order.order;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.orderflow.order.messaging.EventTypes.OrderCreated;
import com.orderflow.order.messaging.Events;

@RestController
@RequestMapping("/orders")
public class OrderController {

    public record NewOrder(@NotBlank String sku,
                           @NotNull @Min(1) @Max(100) Integer quantity,
                           @NotBlank @Email String customerEmail) {
    }

    private final OrderRepository orders;
    private final Events events;

    public OrderController(OrderRepository orders, Events events) {
        this.orders = orders;
        this.events = events;
    }

    /** Saves the order as PENDING and sends order.created. The rest happens through Kafka. */
    @PostMapping
    @Transactional
    public ResponseEntity<CustomerOrder> place(@Valid @RequestBody NewOrder request) {
        CustomerOrder order = orders.save(new CustomerOrder(Events.newId(), request.sku(), request.quantity(),
                request.customerEmail()));
        events.publish("order.created", order.getId(), new OrderCreated(Events.newId(), order.getId(),
                order.getSku(), order.getQuantity(), order.getCustomerEmail()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(order);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerOrder> get(@PathVariable String id) {
        return ResponseEntity.of(orders.findById(id));
    }

    @GetMapping
    public List<CustomerOrder> all() {
        return orders.findAll(Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
