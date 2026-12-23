package com.epam.magazine;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CheckoutForm(
        @NotBlank(message = "Укажите имя")
        @Size(max = 100, message = "Не длиннее 100 символов")
        String customer,

        @NotNull(message = "Укажите телефон")
        @Pattern(regexp = "\\s*\\+?[0-9][0-9 ()-]{5,18}\\s*", message = "Укажите телефон, например +7 900 123-45-67")
        @Size(max = 20, message = "Слишком длинный номер")
        String phone,

        long expectedTotal) {
}
