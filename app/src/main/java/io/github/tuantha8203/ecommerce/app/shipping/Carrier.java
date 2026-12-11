package io.github.tuantha8203.ecommerce.app.shipping;

/**
 * Một hãng vận chuyển (Strategy, như P30). quote() là lời gọi BLOCKING ra ngoài (HTTP):
 * thread gọi nó phải chờ. Với virtual thread, "chờ" gần như miễn phí.
 */
interface Carrier {

    String code();

    CarrierQuote quote(ShipmentRequest request);
}
