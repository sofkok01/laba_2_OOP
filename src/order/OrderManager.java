package order;

import java.util.*;

public class OrderManager implements OrderObserver {
    public static final int MAX_ACTIVE_ORDERS_PER_CUSTOMER = 5;

    private final Map<Integer, Order> orders = new LinkedHashMap<>();
    private final Set<Integer> accountedPaidOrderIds = new HashSet<>();
    private final Map<String, Integer> customerBonusAccounts = new HashMap<>();
    private final List<OrderEvent> eventHistory = new ArrayList<>();
    private int totalRevenue = 0;

    public Order createOrder(String customerId, String region) {
        if (getActiveOrdersCount(customerId) >= MAX_ACTIVE_ORDERS_PER_CUSTOMER) {
            throw new IllegalStateException(
                    String.format("Клиент %s достиг лимита активных заказов (%d)", customerId, MAX_ACTIVE_ORDERS_PER_CUSTOMER));
        }
        Order order = new Order(customerId, region);
        order.addObserver(this);
        orders.put(order.getId(), order);
        return order;
    }

    public int getActiveOrdersCount(String customerId) {
        int count = 0;
        for (Order order : orders.values()) {
            if (order.getCustomerId().equals(customerId) && order.getStatus().isActive()) {
                count++;
            }
        }
        return count;
    }

    public Order getOrderById(int orderId) {
        return orders.get(orderId);
    }

    public List<Order> getOrdersByCustomer(String customerId) {
        List<Order> result = new ArrayList<>();
        for (Order order : orders.values()) {
            if (order.getCustomerId().equals(customerId)) {
                result.add(order);
            }
        }
        return result;
    }

    @Override
    public void onOrderChanged(OrderEvent event) {
        eventHistory.add(event);

        if (event.getNewStatus() == OrderStatus.PAID && !accountedPaidOrderIds.contains(event.getOrderId())) {
            accountedPaidOrderIds.add(event.getOrderId());
            totalRevenue += event.getTotalAmount();

            Order order = orders.get(event.getOrderId());
            if (order != null && order.getCashbackEarned() > 0) {
                customerBonusAccounts.merge(event.getCustomerId(), order.getCashbackEarned(), Integer::sum);
            }
        }
    }

    public int getTotalRevenue() {
        return totalRevenue;
    }

    public int getCustomerBonusBalance(String customerId) {
        return customerBonusAccounts.getOrDefault(customerId, 0);
    }

    public List<OrderEvent> getEventHistory() {
        return Collections.unmodifiableList(eventHistory);
    }
}
