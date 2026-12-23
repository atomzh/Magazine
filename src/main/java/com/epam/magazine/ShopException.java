package com.epam.magazine;

/** Ошибка, текст которой показывается пользователю. */
public class ShopException extends RuntimeException {
    public ShopException(String message) {
        super(message);
    }
}
