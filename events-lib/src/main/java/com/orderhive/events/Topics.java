package com.orderhive.events;

public final class Topics {
    private Topics() {}

    public static final String ORDER_CREATED         = "orders.OrderCreated";
    public static final String PAYMENT_AUTHORIZED    = "payments.PaymentAuthorized";
    public static final String PAYMENT_FAILED        = "payments.PaymentFailed";
    public static final String STOCK_RESERVED        = "inventory.StockReserved";
    public static final String OUT_OF_STOCK          = "inventory.OutOfStock";
    public static final String SHIPMENT_DISPATCHED   = "shipping.ShipmentDispatched";

    public static String dlqOf(String topic) {
        return topic + ".DLQ";
    }
}
