package com.epam.magazine;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Остаток задаётся только при создании, дальше он меняется приходом и расходом. */
public record ProductForm(
        @NotBlank(message = "Укажите название")
        @Size(max = 100, message = "Не длиннее 100 символов")
        String name,

        @NotBlank(message = "Укажите категорию")
        @Size(max = 50, message = "Не длиннее 50 символов")
        String category,

        @NotNull(message = "Выберите картинку")
        @Pattern(regexp = "water|milk|meat|butter|chicken|book|monitor|mouse|box", message = "Выберите картинку из списка")
        String icon,

        @NotNull(message = "Укажите цену")
        @Min(value = 1, message = "Цена должна быть больше нуля")
        @Max(value = 10_000_000, message = "Слишком большая цена")
        Integer price,

        @Min(value = 0, message = "Остаток не может быть отрицательным")
        @Max(value = Products.MAX_STOCK, message = "Слишком большой остаток")
        Integer stock,

        boolean active) {

    static ProductForm empty() {
        return new ProductForm("", "", "box", null, 0, true);
    }

    static ProductForm of(Product p) {
        return new ProductForm(p.name(), p.category(), p.icon(), p.price(), p.stock(), p.active());
    }
}
