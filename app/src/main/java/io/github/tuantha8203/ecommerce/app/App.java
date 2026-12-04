package io.github.tuantha8203.ecommerce.app;

import io.github.tuantha8203.ecommerce.common.Slugs;

public class App {

    public static void main(String[] args) {
        String productName = args.length > 0 ? String.join(" ", args) : "Áo thun nam Đà Lạt";
        System.out.println(productName + " -> " + Slugs.toSlug(productName));
    }
}