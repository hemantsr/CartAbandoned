package com.example.cartabandoned.cart;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/carts")
public class CartController {
    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping
    public CartDtos.CartResponse create(@Valid @RequestBody CartDtos.CreateCartRequest request) {
        return cartService.toResponse(cartService.createCart(request));
    }

    @GetMapping
    public List<CartDtos.CartResponse> list() {
        return cartService.listCarts().stream().map(cartService::toResponse).toList();
    }

    @GetMapping("/{cartId}")
    public CartDtos.CartResponse get(@PathVariable String cartId) {
        return cartService.toResponse(cartService.getCart(cartId));
    }

    @PutMapping("/{cartId}/items")
    public CartDtos.CartResponse replaceItems(
            @PathVariable String cartId,
            @Valid @RequestBody CartDtos.UpdateCartItemsRequest request
    ) {
        return cartService.toResponse(cartService.replaceItems(cartId, request));
    }

    @PostMapping("/{cartId}/checkout")
    public CartDtos.CartResponse checkout(@PathVariable String cartId) {
        return cartService.toResponse(cartService.checkout(cartId));
    }
}
