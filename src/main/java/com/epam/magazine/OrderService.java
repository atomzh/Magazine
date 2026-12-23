package com.epam.magazine;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class OrderService {
    private final Products products;
    private final Orders orders;

    public OrderService(Products products, Orders orders) {
        this.products = products;
        this.orders = orders;
    }

    /**
     * Списывает товары и создаёт заказ: либо всё, либо ничего.
     *
     * @param expectedTotal сумма, которую видел покупатель
     * @return секретный номер, по которому покупатель открывает свой заказ
     */
    @Transactional
    public String place(Map<Long, Integer> cart, long expectedTotal, String customer, String phone) {
        if (cart.isEmpty()) {
            throw new ShopException("Корзина пуста. Добавьте товары из каталога.");
        }
        // Один и тот же порядок блокировок, чтобы встречные заказы не ждали друг друга.
        Map<Product, Integer> lines = new LinkedHashMap<>();
        long total = 0;
        for (var entry : new TreeMap<>(cart).entrySet()) {
            int quantity = entry.getValue();
            Product product = products.findForUpdate(entry.getKey()).filter(Product::active)
                    .orElseThrow(() -> new ShopException("Один из товаров сняли с продажи. Проверьте корзину."));
            if (quantity <= 0) {
                throw new ShopException("Количество должно быть больше нуля.");
            }
            if (quantity > product.stock()) {
                throw new ShopException("«" + product.name() + "»: на складе осталось " + product.stock()
                        + " шт. Уменьшите количество.");
            }
            lines.put(product, quantity);
            total += (long) product.price() * quantity;
        }
        if (total != expectedTotal) {
            throw new ShopException("Состав корзины или цены изменились. Проверьте сумму и оформите заказ ещё раз.");
        }

        String token = UUID.randomUUID().toString();
        long orderId = orders.create(token, customer, phone, total);
        lines.forEach((product, quantity) -> {
            products.changeStock(product.id(), -quantity);
            orders.addItem(orderId, product, quantity);
        });
        return token;
    }

    @Transactional
    public void complete(long orderId) {
        close(orderId, OrderStatus.DONE);
    }

    /** Отменяет заказ и возвращает товары на склад. */
    @Transactional
    public void cancel(long orderId) {
        close(orderId, OrderStatus.CANCELLED);
        orders.find(orderId).orElseThrow().items().stream()
                .filter(item -> item.productId() != null)
                .sorted((a, b) -> a.productId().compareTo(b.productId()))
                .forEach(item -> products.returnStock(item.productId(), item.quantity()));
    }

    private void close(long orderId, OrderStatus status) {
        if (!orders.close(orderId, status)) {
            throw new ShopException("Заказ №" + orderId + " уже закрыт или не существует.");
        }
    }
}
