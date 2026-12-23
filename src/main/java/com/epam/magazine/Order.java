package com.epam.magazine;

import java.time.LocalDateTime;
import java.util.List;

public record Order(long id, String token, String customer, String phone, OrderStatus status, long total,
                    LocalDateTime createdAt, List<Item> items) {

    public record Item(Long productId, String name, int price, int quantity) {
        public long cost() {
            return (long) price * quantity;
        }
    }
}
