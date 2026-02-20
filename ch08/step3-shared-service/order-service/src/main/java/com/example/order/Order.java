package com.example.order;

import java.util.concurrent.atomic.AtomicLong;

public class Order {

    private static final AtomicLong ID_GEN = new AtomicLong(1);

    private Long id;
    private String item;
    private int quantity;
    private double amount;
    private double discountedAmount;

    public Order() {
        this.id = ID_GEN.getAndIncrement();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getItem() { return item; }
    public void setItem(String item) { this.item = item; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public double getAmount() { return amount; }
    public void setAmount(double amount) { this.amount = amount; }
    public double getDiscountedAmount() { return discountedAmount; }
    public void setDiscountedAmount(double discountedAmount) { this.discountedAmount = discountedAmount; }
}
