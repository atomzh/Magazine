package com.epam.magazine;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private static final int PAGE_SIZE = 20;

    private final Products products;
    private final Orders orders;
    private final OrderService orderService;

    public AdminController(Products products, Orders orders, OrderService orderService) {
        this.products = products;
        this.orders = orders;
        this.orderService = orderService;
    }

    @ModelAttribute("newOrders")
    long newOrders() {
        return orders.countNew();
    }

    @GetMapping
    String dashboard(Model model) {
        LocalDate today = LocalDate.now();
        model.addAttribute("revenueToday", orders.revenueSince(today));
        model.addAttribute("ordersToday", orders.countSince(today));
        model.addAttribute("revenueWeek", orders.revenueSince(today.minusDays(6)));
        model.addAttribute("lowStock", products.lowStock());
        model.addAttribute("orders", orders.list(OrderStatus.NEW, 5, 0));
        return "admin/dashboard";
    }

    // --- Заказы ---

    @GetMapping("/orders")
    String orders(@RequestParam(required = false) OrderStatus status,
                  @RequestParam(defaultValue = "1") int page, Model model) {
        page = Math.min(Math.max(page, 1), 1_000_000);
        List<Order> found = orders.list(status, PAGE_SIZE + 1, (page - 1) * PAGE_SIZE);
        model.addAttribute("orders", found.stream().limit(PAGE_SIZE).toList());
        model.addAttribute("hasNext", found.size() > PAGE_SIZE);
        model.addAttribute("page", page);
        model.addAttribute("status", status);
        model.addAttribute("statuses", OrderStatus.values());
        return "admin/orders";
    }

    @PostMapping("/orders/{id}/done")
    String complete(@PathVariable long id, RedirectAttributes flash) {
        return closeOrder(() -> orderService.complete(id), "Заказ №" + id + " выдан.", flash);
    }

    @PostMapping("/orders/{id}/cancel")
    String cancel(@PathVariable long id, RedirectAttributes flash) {
        return closeOrder(() -> orderService.cancel(id),
                "Заказ №" + id + " отменён, товары вернулись на склад.", flash);
    }

    private String closeOrder(Runnable action, String success, RedirectAttributes flash) {
        try {
            action.run();
            flash.addFlashAttribute("notice", success);
        } catch (ShopException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/orders";
    }

    // --- Товары ---

    @GetMapping("/products")
    String products(Model model) {
        model.addAttribute("products", products.all());
        return "admin/products";
    }

    @GetMapping("/products/new")
    String newProduct(Model model) {
        return productForm(null, ProductForm.empty(), model);
    }

    @PostMapping("/products/new")
    String create(@Valid @ModelAttribute("form") ProductForm form, BindingResult errors,
                  Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return productForm(null, null, model);
        }
        products.create(form);
        flash.addFlashAttribute("notice", "Товар «" + form.name().strip() + "» добавлен.");
        return "redirect:/admin/products";
    }

    @GetMapping("/products/{id}")
    String editProduct(@PathVariable long id, Model model) {
        return productForm(id, ProductForm.of(products.find(id).orElseThrow(AdminController::notFound)), model);
    }

    @PostMapping("/products/{id}")
    String update(@PathVariable long id, @Valid @ModelAttribute("form") ProductForm form, BindingResult errors,
                  Model model, RedirectAttributes flash) {
        if (errors.hasErrors()) {
            return productForm(id, null, model);
        }
        if (!products.update(id, form)) {
            throw notFound();
        }
        flash.addFlashAttribute("notice", "Товар «" + form.name().strip() + "» сохранён.");
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/stock")
    String changeStock(@PathVariable long id, @RequestParam int delta, RedirectAttributes flash) {
        Product product = products.find(id).orElseThrow(AdminController::notFound);
        if (products.changeStock(id, delta)) {
            flash.addFlashAttribute("notice", "Остаток «" + product.name() + "» изменён на "
                    + (delta > 0 ? "+" : "") + delta + ".");
        } else {
            flash.addFlashAttribute("error", "«" + product.name() + "»: остаток должен быть от 0 до "
                    + Products.MAX_STOCK + ", сейчас " + product.stock() + ".");
        }
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/delete")
    String delete(@PathVariable long id, RedirectAttributes flash) {
        if (products.delete(id)) {
            flash.addFlashAttribute("notice", "Товар удалён. В старых заказах он сохранился.");
        }
        return "redirect:/admin/products";
    }

    private String productForm(Long id, ProductForm form, Model model) {
        if (form != null) {
            model.addAttribute("form", form);
        }
        model.addAttribute("productId", id);
        model.addAttribute("categories", products.allCategories());
        model.addAttribute("icons", ICONS);
        return "admin/product-form";
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    private static final Map<String, String> ICONS = new LinkedHashMap<>();

    static {
        ICONS.put("box", "Коробка");
        ICONS.put("water", "Вода");
        ICONS.put("milk", "Молоко");
        ICONS.put("butter", "Масло");
        ICONS.put("meat", "Мясо");
        ICONS.put("chicken", "Курица");
        ICONS.put("book", "Книга");
        ICONS.put("monitor", "Монитор");
        ICONS.put("mouse", "Мышь");
    }
}
