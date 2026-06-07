package com.example.cartabandoned.campaign;

import com.example.cartabandoned.cart.CartItem;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class TemplateRenderer {
    public String render(String template, String userId, String cartId, List<CartItem> items) {
        int itemCount = items.stream().mapToInt(CartItem::quantity).sum();
        String itemNames = items.stream().map(CartItem::name).collect(Collectors.joining(", "));
        BigDecimal cartValue = items.stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, String> values = Map.of(
                "{{userId}}", userId,
                "{{cartId}}", cartId,
                "{{itemCount}}", String.valueOf(itemCount),
                "{{itemNames}}", itemNames,
                "{{cartValue}}", cartValue.toPlainString()
        );
        String rendered = template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            rendered = rendered.replace(entry.getKey(), entry.getValue());
        }
        return rendered;
    }
}
