package com.epam.magazine;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import java.util.LinkedHashMap;
import java.util.Map;

/** Корзина посетителя: товар → количество. Живёт в сессии. */
@Component
@SessionScope
public class Cart {
    private final Map<Long, Integer> quantities = new LinkedHashMap<>();

    public synchronized void set(long productId, int quantity) {
        if (quantity <= 0) {
            quantities.remove(productId);
        } else {
            quantities.put(productId, quantity);
        }
    }

    public synchronized Map<Long, Integer> contents() {
        return new LinkedHashMap<>(quantities);
    }

    public synchronized void clear() {
        quantities.clear();
    }
}
