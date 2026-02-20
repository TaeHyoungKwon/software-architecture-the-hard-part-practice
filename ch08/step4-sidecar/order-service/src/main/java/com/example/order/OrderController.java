package com.example.order;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final Map<Long, Order> store = new ConcurrentHashMap<>();

    @PostMapping
    public ResponseEntity<Order> create(@RequestBody Order request) {
        Order saved = new Order();
        saved.setItem(request.getItem());
        saved.setQuantity(request.getQuantity());
        saved.setAmount(request.getAmount());
        store.put(saved.getId(), saved);
        return ResponseEntity.ok(saved);
    }

    @GetMapping
    public Collection<Order> list() {
        return store.values();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Order> get(@PathVariable Long id) {
        Order order = store.get(id);
        return order != null ? ResponseEntity.ok(order) : ResponseEntity.notFound().build();
    }
}
