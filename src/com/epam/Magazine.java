package com.epam;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Scanner;

public class Magazine {

    public Magazine(int persons, Scanner scanner) throws FileNotFoundException {
        Goods goods = new Goods();
        goods.addGoods();
        for (int i = 0; i <persons ; i++) {
            new Client(goods, scanner).selectGoods();
        }
        try {
            goods.goodsReader();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
