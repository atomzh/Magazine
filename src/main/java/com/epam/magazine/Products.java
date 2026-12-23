package com.epam.magazine;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class Products {
    public static final int MAX_STOCK = 1_000_000;

    private final JdbcClient db;

    public Products(JdbcClient db) {
        this.db = db;
    }

    /** Товары витрины. Пустая строка в фильтре означает «все». */
    public List<Product> search(String query, String category) {
        return db.sql("""
                        SELECT * FROM products
                        WHERE active AND LOCATE(LOWER(:query), LOWER(name)) > 0
                          AND (:category = '' OR category = :category)
                        ORDER BY category, name""")
                .param("query", query).param("category", category)
                .query(Product.class).list();
    }

    public List<String> activeCategories() {
        return db.sql("SELECT DISTINCT category FROM products WHERE active ORDER BY category")
                .query(String.class).list();
    }

    public List<String> allCategories() {
        return db.sql("SELECT DISTINCT category FROM products ORDER BY category").query(String.class).list();
    }

    public List<Product> all() {
        return db.sql("SELECT * FROM products ORDER BY active DESC, category, name").query(Product.class).list();
    }

    public List<Product> lowStock() {
        return db.sql("SELECT * FROM products WHERE active AND stock <= :limit ORDER BY stock, name")
                .param("limit", Product.LOW_STOCK).query(Product.class).list();
    }

    public Optional<Product> find(long id) {
        return db.sql("SELECT * FROM products WHERE id = :id").param("id", id).query(Product.class).optional();
    }

    /** Читает товар и блокирует строку до конца транзакции. */
    public Optional<Product> findForUpdate(long id) {
        return db.sql("SELECT * FROM products WHERE id = :id FOR UPDATE")
                .param("id", id).query(Product.class).optional();
    }

    public void create(ProductForm form) {
        db.sql("""
                        INSERT INTO products (name, category, icon, price, stock, active)
                        VALUES (:name, :category, :icon, :price, :stock, :active)""")
                .param("name", form.name().strip()).param("category", form.category().strip())
                .param("icon", form.icon()).param("price", form.price())
                .param("stock", form.stock() == null ? 0 : form.stock()).param("active", form.active())
                .update();
    }

    public boolean update(long id, ProductForm form) {
        return db.sql("""
                        UPDATE products SET name = :name, category = :category, icon = :icon,
                               price = :price, active = :active
                        WHERE id = :id""")
                .param("name", form.name().strip()).param("category", form.category().strip())
                .param("icon", form.icon()).param("price", form.price())
                .param("active", form.active()).param("id", id)
                .update() == 1;
    }

    /** Меняет остаток на delta. Возвращает false, если товара нет или остаток вышел бы за границы. */
    public boolean changeStock(long id, int delta) {
        return db.sql("""
                        UPDATE products SET stock = stock + :delta
                        WHERE id = :id AND CAST(stock AS BIGINT) + :delta BETWEEN 0 AND :max""")
                .param("delta", delta).param("id", id).param("max", MAX_STOCK)
                .update() == 1;
    }

    /** Возврат из отменённого заказа: товар вернулся физически, верхняя граница не применяется. */
    public void returnStock(long id, int quantity) {
        db.sql("UPDATE products SET stock = stock + :quantity WHERE id = :id")
                .param("quantity", quantity).param("id", id).update();
    }

    public boolean delete(long id) {
        return db.sql("DELETE FROM products WHERE id = :id").param("id", id).update() == 1;
    }
}
