package com.example.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final Map<Long, Payment> store = new ConcurrentHashMap<>();
    private final RestTemplate restTemplate;

    @Value("${discount.service.url}")
    private String discountServiceUrl;

    public PaymentController(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @PostMapping
    public ResponseEntity<Payment> create(@RequestBody Payment request) {
        // discount-service 호출하여 할인 금액 계산
        Map result = restTemplate.getForObject(
                discountServiceUrl + "/discounts?amount=" + request.getAmount(), Map.class);
        double finalAmount = ((Number) result.get("finalAmount")).doubleValue();

        Payment saved = new Payment();
        saved.setOrderId(request.getOrderId());
        saved.setAmount(request.getAmount());
        saved.setDiscountedAmount(finalAmount);
        saved.setStatus("COMPLETED");
        store.put(saved.getId(), saved);
        return ResponseEntity.ok(saved);
    }

    @GetMapping
    public Collection<Payment> list() {
        return store.values();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Payment> get(@PathVariable Long id) {
        Payment payment = store.get(id);
        return payment != null ? ResponseEntity.ok(payment) : ResponseEntity.notFound().build();
    }
}
