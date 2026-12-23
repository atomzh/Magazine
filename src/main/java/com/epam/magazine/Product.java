package com.epam.magazine;

public record Product(long id, String name, String category, String icon, int price, int stock, boolean active) {
    public static final int LOW_STOCK = 5;

    public boolean lowStock() {
        return stock <= LOW_STOCK;
    }
}
