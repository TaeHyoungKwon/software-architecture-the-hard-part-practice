package com.example.payment;

import java.util.concurrent.atomic.AtomicLong;

public class Payment {

    private static final AtomicLong ID_GEN = new AtomicLong(1);

    private Long id;
    private Long orderId;
    private double amount;
    private double discountedAmount;
    private String status;

    public Payment() {
        this.id = ID_GEN.getAndIncrement();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public double getDiscountedAmount() { return discountedAmount; }
    public void setDiscountedAmount(double discountedAmount) { this.discountedAmount = discountedAmount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
