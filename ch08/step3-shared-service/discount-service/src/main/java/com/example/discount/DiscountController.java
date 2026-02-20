package com.example.discount;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class DiscountController {

    private static final double DISCOUNT_RATE = 0.1;

    @GetMapping("/discounts")
    public Map<String, Object> calculate(@RequestParam double amount) {
        double discounted = amount * (1 - DISCOUNT_RATE);
        return Map.of(
                "originalAmount", amount,
                "discountRate", DISCOUNT_RATE,
                "finalAmount", discounted
        );
    }
}
