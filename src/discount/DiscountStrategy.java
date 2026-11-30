package discount;

import order.Order;

public interface DiscountStrategy {
    String getName();
    void apply(Order order);
}
