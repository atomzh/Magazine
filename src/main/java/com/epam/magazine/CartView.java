package com.epam.magazine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Корзина с актуальными ценами и остатками. */
public record CartView(List<Line> lines) {

    public record Line(Product product, int quantity) {
        public long cost() {
            return (long) product.price() * quantity;
        }

        public boolean available() {
            return quantity <= product.stock();
        }
    }

    /** Товары, снятые с продажи, из корзины пропадают. */
    static CartView of(Cart cart, Products products) {
        List<Line> lines = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : cart.contents().entrySet()) {
            products.find(entry.getKey()).filter(Product::active).ifPresentOrElse(
                    product -> lines.add(new Line(product, entry.getValue())),
                    () -> cart.set(entry.getKey(), 0));
        }
        return new CartView(lines);
    }

    public long total() {
        return lines.stream().mapToLong(Line::cost).sum();
    }

    public int count() {
        return lines.stream().mapToInt(Line::quantity).sum();
    }

    public int quantityOf(long productId) {
        return lines.stream().filter(l -> l.product().id() == productId).mapToInt(Line::quantity).sum();
    }

    public boolean ready() {
        return !lines.isEmpty() && lines.stream().allMatch(Line::available);
    }
}
