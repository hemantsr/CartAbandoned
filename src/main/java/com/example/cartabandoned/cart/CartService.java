package com.example.cartabandoned.cart;

import com.example.cartabandoned.common.ConflictException;
import com.example.cartabandoned.common.IdGenerator;
import com.example.cartabandoned.common.JsonUtils;
import com.example.cartabandoned.common.NotFoundException;
import com.example.cartabandoned.detector.AbandonedCartDetectorService;
import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class CartService {
    private static final TypeReference<List<CartItem>> CART_ITEMS = new TypeReference<>() {};

    private final CartRepository repository;
    private final JsonUtils jsonUtils;
    private final IdGenerator idGenerator;
    private final Clock clock;
    private final AbandonedCartDetectorService detectorService;

    public CartService(
            CartRepository repository,
            JsonUtils jsonUtils,
            IdGenerator idGenerator,
            Clock clock,
            @Lazy AbandonedCartDetectorService detectorService
    ) {
        this.repository = repository;
        this.jsonUtils = jsonUtils;
        this.idGenerator = idGenerator;
        this.clock = clock;
        this.detectorService = detectorService;
    }

    @Transactional
    public CartEntity createCart(CartDtos.CreateCartRequest request) {
        List<CartItem> items = toItems(request.items());
        requireItems(items);
        Instant now = Instant.now(clock);
        CartEntity cart = new CartEntity();
        cart.setId(idGenerator.nextId());
        cart.setUserId(request.userId());
        cart.setStatus(CartStatus.ACTIVE);
        cart.setItemsJson(jsonUtils.toJson(items));
        cart.setCreatedAt(now);
        cart.setLastUpdatedAt(now);
        CartEntity saved = repository.save(cart);
        detectorService.onCartChanged(saved.getId(), saved.getLastUpdatedAt());
        return saved;
    }

    public List<CartEntity> listCarts() {
        return repository.findAll();
    }

    public CartEntity getCart(String cartId) {
        return repository.findById(cartId).orElseThrow(() -> new NotFoundException("Cart not found: " + cartId));
    }

    public List<CartItem> getItems(CartEntity cart) {
        return jsonUtils.fromJson(cart.getItemsJson(), CART_ITEMS);
    }

    @Transactional
    public CartEntity replaceItems(String cartId, CartDtos.UpdateCartItemsRequest request) {
        CartEntity cart = getCart(cartId);
        requireActive(cart);
        List<CartItem> items = toItems(request.items());
        Instant now = Instant.now(clock);
        cart.setItemsJson(jsonUtils.toJson(items));
        cart.setLastUpdatedAt(now);
        if (items.isEmpty()) {
            cart.setStatus(CartStatus.EMPTIED);
            CartEntity saved = repository.save(cart);
            detectorService.onCartClosed(saved.getId(), "CART_EMPTIED");
            return saved;
        }
        cart.setStatus(CartStatus.ACTIVE);
        CartEntity saved = repository.save(cart);
        detectorService.onCartChanged(saved.getId(), saved.getLastUpdatedAt());
        return saved;
    }

    @Transactional
    public CartEntity checkout(String cartId) {
        CartEntity cart = getCart(cartId);
        requireActive(cart);
        if (getItems(cart).isEmpty()) {
            throw new ConflictException("Cannot checkout empty cart");
        }
        cart.setStatus(CartStatus.CHECKED_OUT);
        cart.setLastUpdatedAt(Instant.now(clock));
        CartEntity saved = repository.save(cart);
        detectorService.onCartClosed(saved.getId(), "CART_CHECKED_OUT");
        return saved;
    }

    public CartDtos.CartResponse toResponse(CartEntity cart) {
        return new CartDtos.CartResponse(
                cart.getId(),
                cart.getUserId(),
                cart.getStatus(),
                getItems(cart).stream().map(CartService::toDto).toList(),
                cart.getLastUpdatedAt(),
                cart.getCreatedAt()
        );
    }

    private void requireActive(CartEntity cart) {
        if (cart.getStatus() != CartStatus.ACTIVE) {
            throw new ConflictException("Cart is not active: " + cart.getId());
        }
    }

    private void requireItems(List<CartItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Cart must contain at least one item");
        }
    }

    private static List<CartItem> toItems(List<CartDtos.CartItemDto> itemDtos) {
        return itemDtos.stream()
                .map(item -> new CartItem(item.sku(), item.name(), item.quantity(), item.unitPrice()))
                .toList();
    }

    private static CartDtos.CartItemDto toDto(CartItem item) {
        return new CartDtos.CartItemDto(item.sku(), item.name(), item.quantity(), item.unitPrice());
    }
}
