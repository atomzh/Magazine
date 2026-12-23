package com.epam.magazine;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class Orders {
    private final JdbcClient db;

    public Orders(JdbcClient db) {
        this.db = db;
    }

    private final RowMapper<Order> mapper = (rs, n) -> new Order(
            rs.getLong("id"), rs.getString("token"), rs.getString("customer"), rs.getString("phone"),
            OrderStatus.valueOf(rs.getString("status")), rs.getLong("total"),
            rs.getObject("created_at", LocalDateTime.class), items(rs.getLong("id")));

    private List<Order.Item> items(long orderId) {
        return db.sql("SELECT product_id, name, price, quantity FROM order_items WHERE order_id = :id ORDER BY name")
                .param("id", orderId).query(Order.Item.class).list();
    }

    public Optional<Order> find(long id) {
        return db.sql("SELECT * FROM orders WHERE id = :id").param("id", id).query(mapper).optional();
    }

    public Optional<Order> findByToken(String token) {
        return db.sql("SELECT * FROM orders WHERE token = :token").param("token", token).query(mapper).optional();
    }

    /** Свежие заказы сверху; status == null означает «все». */
    public List<Order> list(OrderStatus status, int limit, int offset) {
        return db.sql("""
                        SELECT * FROM orders WHERE :status = '' OR status = :status
                        ORDER BY id DESC LIMIT :limit OFFSET :offset""")
                .param("status", status == null ? "" : status.name())
                .param("limit", limit).param("offset", offset)
                .query(mapper).list();
    }

    public long create(String token, String customer, String phone, long total) {
        var key = new GeneratedKeyHolder();
        db.sql("""
                        INSERT INTO orders (token, customer, phone, status, total, created_at)
                        VALUES (:token, :customer, :phone, 'NEW', :total, :now)""")
                .param("token", token).param("customer", customer).param("phone", phone)
                .param("total", total).param("now", LocalDateTime.now())
                .update(key, "id");
        return key.getKey().longValue();
    }

    public void addItem(long orderId, Product product, int quantity) {
        db.sql("""
                        INSERT INTO order_items (order_id, product_id, name, price, quantity)
                        VALUES (:order, :product, :name, :price, :quantity)""")
                .param("order", orderId).param("product", product.id()).param("name", product.name())
                .param("price", product.price()).param("quantity", quantity)
                .update();
    }

    /** Закрыть можно только новый заказ. Возвращает false, если его уже закрыли. */
    public boolean close(long id, OrderStatus status) {
        return db.sql("UPDATE orders SET status = :status WHERE id = :id AND status = 'NEW'")
                .param("status", status.name()).param("id", id).update() == 1;
    }

    public long countNew() {
        return db.sql("SELECT COUNT(*) FROM orders WHERE status = 'NEW'").query(Long.class).single();
    }

    public long countSince(LocalDate day) {
        return db.sql("SELECT COUNT(*) FROM orders WHERE status <> 'CANCELLED' AND created_at >= :day")
                .param("day", day.atStartOfDay()).query(Long.class).single();
    }

    public long revenueSince(LocalDate day) {
        return db.sql("""
                        SELECT COALESCE(SUM(total), 0) FROM orders
                        WHERE status <> 'CANCELLED' AND created_at >= :day""")
                .param("day", day.atStartOfDay()).query(Long.class).single();
    }
}
