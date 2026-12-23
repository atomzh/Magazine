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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ShopController {
    private final Products products;
    private final Orders orders;
    private final OrderService orderService;
    private final Cart cart;

    public ShopController(Products products, Orders orders, OrderService orderService, Cart cart) {
        this.products = products;
        this.orders = orders;
        this.orderService = orderService;
        this.cart = cart;
    }

    @GetMapping("/")
    String catalog(@RequestParam(defaultValue = "") String q,
                   @RequestParam(defaultValue = "") String category, Model model) {
        model.addAttribute("q", q.strip());
        model.addAttribute("category", category);
        model.addAttribute("categories", products.activeCategories());
        model.addAttribute("products", products.search(q.strip(), category));
        model.addAttribute("cart", CartView.of(cart, products));
        return "catalog";
    }

    @GetMapping("/cart")
    String cart(Model model) {
        model.addAttribute("form", new CheckoutForm("", "", 0));
        model.addAttribute("cart", CartView.of(cart, products));
        return "cart";
    }

    /** Ставит количество товара в корзине; ноль убирает товар. */
    @PostMapping("/cart/{id}")
    String setQuantity(@PathVariable long id, @RequestParam int quantity,
                       @RequestParam(defaultValue = "") String from, RedirectAttributes flash) {
        Product product = products.find(id).filter(Product::active).orElse(null);
        if (product == null) {
            cart.set(id, 0);
            flash.addFlashAttribute("error", "Этот товар сняли с продажи.");
        } else if (quantity > product.stock()) {
            cart.set(id, product.stock());
            flash.addFlashAttribute("error",
                    "«" + product.name() + "»: на складе только " + product.stock() + " шт.");
        } else {
            cart.set(id, quantity);
        }
        return "cart".equals(from) ? "redirect:/cart" : "redirect:/";
    }

    @PostMapping("/checkout")
    String checkout(@Valid @ModelAttribute("form") CheckoutForm form, BindingResult errors, Model model) {
        if (!errors.hasErrors()) {
            try {
                String token = orderService.place(cart.contents(), form.expectedTotal(),
                        form.customer().strip(), form.phone().strip());
                cart.clear();
                return "redirect:/order/" + token;
            } catch (ShopException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        model.addAttribute("cart", CartView.of(cart, products));
        return "cart";
    }

    @GetMapping("/order/{token}")
    String order(@PathVariable String token, Model model) {
        model.addAttribute("order", orders.findByToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        model.addAttribute("cart", CartView.of(cart, products));
        return "order";
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }
}
