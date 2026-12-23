package com.epam.magazine;

public enum OrderStatus {
    NEW("Новый"),
    DONE("Выдан"),
    CANCELLED("Отменён");

    private final String title;

    OrderStatus(String title) {
        this.title = title;
    }

    public String getTitle() {
        return title;
    }
}
