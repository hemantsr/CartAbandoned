package com.example.cartabandoned.cart;

import java.math.BigDecimal;

public record CartItem(String sku, String name, int quantity, BigDecimal unitPrice) {
}
