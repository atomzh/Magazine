package com.epam;

import java.util.Scanner;

public class Client {
    private final Goods goods;
    private final Scanner scanner;

    public Client(Goods goods, Scanner scanner) {
        this.goods = goods;
        this.scanner = scanner;
    }

    public void selectGoods() {
        goods.showGoods();
        System.out.println("Выше показано сколько всего товара на складе и его стоимость.\n" +
                "Укажите количество вида товара у покупателя");
        int quantity = Integer.parseInt(scanner.next());

        String clientGoods;
        int quantityGoods;
        int totalCost = 0;
        System.out.println("Напишите наименование товара и количество:");

        for (int i = 0; i < quantity ; i++) {
            clientGoods = scanner.next();
            quantityGoods = Integer.parseInt(scanner.next());
            try {
                totalCost += goods.reductionOfGoods(clientGoods, quantityGoods);
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
        System.out.println("Итого вышло: "+totalCost);
    }
}
