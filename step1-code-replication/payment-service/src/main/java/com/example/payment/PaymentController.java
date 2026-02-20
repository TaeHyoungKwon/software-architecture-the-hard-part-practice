package com.example.payment;

import com.example.payment.util.LoggingUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final Map<Long, Payment> store = new ConcurrentHashMap<>();

    @PostMapping
    public ResponseEntity<Payment> create(@RequestBody Payment request) {
        LoggingUtil.log("POST", "/payments");
        Payment saved = new Payment();
        saved.setOrderId(request.getOrderId());
        saved.setAmount(request.getAmount());
        saved.setStatus("COMPLETED");
        store.put(saved.getId(), saved);
        return ResponseEntity.ok(saved);
    }

    @GetMapping
    public Collection<Payment> list() {
        LoggingUtil.log("GET", "/payments");
        return store.values();
    }

    @GetMapping("/{id}")
    public ResponseEntity<Payment> get(@PathVariable Long id) {
        LoggingUtil.log("GET", "/payments/" + id);
        Payment payment = store.get(id);
        return payment != null ? ResponseEntity.ok(payment) : ResponseEntity.notFound().build();
    }
}
