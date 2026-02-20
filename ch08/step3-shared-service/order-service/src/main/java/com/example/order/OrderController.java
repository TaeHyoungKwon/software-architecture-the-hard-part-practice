package com.example.order;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final Map<Long, Order> store = new ConcurrentHashMap<>();
    private final RestTemplate restTemplate;

    @Value("${discount.service.url}")
    private String discountServiceUrl;

    public OrderController(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @PostMapping
    public ResponseEntity<Order> create(@RequestBody Order request) {
        // discount-service 호출하여 할인 금액 계산
        Map result = restTemplate.getForObject(
                discountServiceUrl + "/discounts?amount=" + request.getAmount(), Map.class);
        double finalAmount = ((Number) result.get("finalAmount")).doubleValue();

        Order saved = new Order();
        saved.setItem(request.getItem());
        saved.setQuantity(request.getQuantity());
        saved.setAmount(request.getAmount());
        saved.setDiscountedAmount(finalAmount);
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
