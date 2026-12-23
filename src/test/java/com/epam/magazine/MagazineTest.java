package com.epam.magazine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:test;DB_CLOSE_DELAY=-1",
        "shop.admin.login=admin", "shop.admin.password=test-password"})
@AutoConfigureMockMvc
class MagazineTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient db;
    @Autowired Products products;
    @Autowired Orders orders;
    @Autowired OrderService service;

    long milk;
    long water;

    @BeforeEach
    void reset() {
        db.sql("DELETE FROM orders").update();
        db.sql("DELETE FROM products").update();
        products.create(new ProductForm("Молоко", "Продукты", "milk", 300, 20, true));
        products.create(new ProductForm("Вода", "Продукты", "water", 150, 100, true));
        milk = id("Молоко");
        water = id("Вода");
    }

    long id(String name) {
        return products.all().stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow().id();
    }

    int stock(long id) {
        return products.find(id).orElseThrow().stock();
    }

    @Test
    void orderReducesStockAndKeepsPrice() {
        String token = service.place(Map.of(milk, 5, water, 2), 1800, "Анна", "+79001234567");
        assertEquals(15, stock(milk));
        assertEquals(98, stock(water));

        products.update(milk, new ProductForm("Молоко 3%", "Продукты", "milk", 999, null, true));
        Order order = orders.findByToken(token).orElseThrow();
        assertEquals(1800, order.total());
        assertTrue(order.items().stream().anyMatch(i -> i.name().equals("Молоко") && i.price() == 300));
    }

    @Test
    void rejectedOrderChangesNothing() {
        assertThrows(ShopException.class, () -> service.place(Map.of(milk, 5, water, 101), 16650, "А", "1"));
        assertThrows(ShopException.class, () -> service.place(Map.of(milk, -5), -1500, "А", "1"));
        assertThrows(ShopException.class, () -> service.place(Map.of(milk, 1), 200, "А", "1"));
        assertThrows(ShopException.class, () -> service.place(Map.of(), 0, "А", "1"));
        assertEquals(20, stock(milk));
        assertEquals(100, stock(water));
        assertTrue(orders.list(null, 10, 0).isEmpty());
    }

    @Test
    void simultaneousBuyersCannotOversell() throws Exception {
        var sold = new AtomicInteger();
        List<Callable<Void>> buyers = IntStream.range(0, 30).<Callable<Void>>mapToObj(i -> () -> {
            try {
                service.place(Map.of(milk, 1), 300, "Покупатель " + i, "123456");
                sold.incrementAndGet();
            } catch (ShopException expected) {
                // товар закончился
            }
            return null;
        }).toList();
        try (var pool = new AutoClosePool(8)) {
            for (var result : pool.executor.invokeAll(buyers)) {
                result.get();
            }
        }
        assertEquals(20, sold.get());
        assertEquals(0, stock(milk));
    }

    record AutoClosePool(java.util.concurrent.ExecutorService executor) implements AutoCloseable {
        AutoClosePool(int threads) {
            this(Executors.newFixedThreadPool(threads));
        }

        @Override
        public void close() {
            executor.shutdown();
        }
    }

    @Test
    void cancelReturnsStockOnlyOnce() {
        service.place(Map.of(milk, 5), 1500, "Анна", "123456");
        long order = orders.list(OrderStatus.NEW, 1, 0).get(0).id();
        service.cancel(order);
        assertEquals(20, stock(milk));
        assertThrows(ShopException.class, () -> service.cancel(order));
        assertThrows(ShopException.class, () -> service.complete(order));
        assertEquals(20, stock(milk));
    }

    @Test
    void deletedProductStaysInOldOrder() {
        String token = service.place(Map.of(milk, 5), 1500, "Анна", "123456");
        assertTrue(products.delete(milk));
        Order order = orders.findByToken(token).orElseThrow();
        assertEquals("Молоко", order.items().get(0).name());
        service.cancel(order.id());
    }

    @Test
    void stockCannotGoNegative() {
        assertFalse(products.changeStock(milk, -21));
        assertFalse(products.changeStock(milk, Integer.MAX_VALUE));
        assertTrue(products.changeStock(milk, -20));
        assertEquals(0, stock(milk));
    }

    @Test
    void buyerGoesFromCatalogToOrder() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(get("/").param("q", "МОЛ").session(session))
                .andExpect(content().string(containsString("Молоко")))
                .andExpect(content().string(not(containsString("Вода"))));
        mvc.perform(get("/").session(session)).andExpect(content().string(not(containsString("class=\"stepper\""))));
        mvc.perform(post("/cart/" + milk).param("quantity", "2").session(session).with(csrf()))
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/checkout").param("customer", "").param("phone", "abc").param("expectedTotal", "600")
                        .session(session).with(csrf()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Укажите имя")));
        String url = mvc.perform(post("/checkout").param("customer", "<b>Анна</b>").param("phone", "+7 900 123-45-67")
                        .param("expectedTotal", "600").session(session).with(csrf()))
                .andExpect(redirectedUrlPattern("/order/*")).andReturn().getResponse().getRedirectedUrl();
        mvc.perform(get(url)).andExpect(content().string(containsString("&lt;b&gt;Анна")));
        assertEquals(18, stock(milk));
        mvc.perform(get("/order/unknown")).andExpect(status().isNotFound());
    }

    @Test
    void cartIsLimitedByStock() throws Exception {
        var session = new MockHttpSession();
        mvc.perform(post("/cart/" + milk).param("quantity", "50").param("from", "cart").session(session).with(csrf()))
                .andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").session(session)).andExpect(content().string(containsString("value=\"6000\"")))
                .andExpect(content().string(containsString("6\u00a0000\u00a0₽")));
    }

    @Test
    void adminIsClosedForGuests() throws Exception {
        for (String page : List.of("/admin", "/admin/orders", "/admin/products", "/admin/products/new")) {
            mvc.perform(get(page)).andExpect(redirectedUrl("/login"));
        }
        mvc.perform(post("/admin/products/" + milk + "/delete").with(csrf())).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/admin/products/" + milk + "/delete").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        assertTrue(products.find(milk).isPresent());

        mvc.perform(post("/login").param("username", "admin").param("password", "wrong").with(csrf()))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").param("username", "admin").param("password", "test-password").with(csrf()))
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void adminManagesProducts() throws Exception {
        var admin = user("admin").roles("ADMIN");
        mvc.perform(post("/admin/products/new").param("name", "Хлеб").param("category", "Продукты")
                        .param("icon", "box").param("price", "0").param("stock", "5").param("active", "true")
                        .with(admin).with(csrf()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Цена должна быть больше нуля")));
        mvc.perform(post("/admin/products/new").param("name", "Хлеб").param("category", "Продукты")
                        .param("icon", "box").param("price", "90").param("stock", "5").param("active", "true")
                        .with(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/products"));
        long bread = id("Хлеб");
        mvc.perform(post("/admin/products/" + bread + "/stock").param("delta", "10").with(admin).with(csrf()));
        assertEquals(15, stock(bread));

        // Снятая галочка приходит только как _active
        mvc.perform(post("/admin/products/" + bread).param("name", "Хлеб").param("category", "Продукты")
                        .param("icon", "box").param("price", "95").param("_active", "on").with(admin).with(csrf()))
                .andExpect(redirectedUrl("/admin/products"));
        Product saved = products.find(bread).orElseThrow();
        assertFalse(saved.active());
        assertEquals(95, saved.price());
        assertEquals(15, saved.stock());
        mvc.perform(get("/")).andExpect(content().string(not(containsString("Хлеб"))));
        for (String page : List.of("/admin", "/admin/orders?status=NEW", "/admin/products", "/admin/products/" + bread)) {
            mvc.perform(get(page).with(admin)).andExpect(status().isOk());
        }
    }
}
