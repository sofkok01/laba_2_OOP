package delivery;

import model.attributes.Price;
import order.Order;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DeliveryProxy implements DeliveryStrategy {
    private final DeliveryStrategy realStrategy;
    private final Map<String, Price> cache;
    private final List<String> logs;

    public DeliveryProxy(DeliveryStrategy realStrategy) {
        if (realStrategy == null) {
            throw new IllegalArgumentException("Реальная стратегия доставки не может быть null");
        }
        this.realStrategy = realStrategy;
        this.cache = new HashMap<>();
        this.logs = new ArrayList<>();
    }

    @Override
    public String getName() {
        return realStrategy.getName() + " (через Proxy)";
    }

    @Override
    public boolean isAvailable(Order order) {
        boolean available = realStrategy.isAvailable(order);
        String orderInfo = (order == null) ? "null" : "#" + order.getId();
        logs.add(String.format("[Проверка доступности] %s для заказа %s -> %s",
                realStrategy.getName(), orderInfo, available ? "ДОСТУПНО" : "НЕДОСТУПНО"));
        return available;
    }

    @Override
    public Price calculateCost(Order order) {
        if (!isAvailable(order)) {
            String msg = String.format("[Отказ] %s недоступна для заказа #%d",
                    realStrategy.getName(), order != null ? order.getId() : -1);
            logs.add(msg);
            throw new IllegalStateException(msg);
        }

        String cacheKey = buildCacheKey(order);

        if (cache.containsKey(cacheKey)) {
            Price cachedPrice = cache.get(cacheKey);
            logs.add(String.format("Стоимость %s для заказа #%d взята из кеша: %s",
                    realStrategy.getName(), order.getId(), cachedPrice));
            return new Price(cachedPrice.getValue());
        }

        Price calculatedPrice = realStrategy.calculateCost(order);
        cache.put(cacheKey, new Price(calculatedPrice.getValue()));
        logs.add(String.format("Выполнен новый расчет %s для заказа #%d: %s",
                realStrategy.getName(), order.getId(), calculatedPrice));

        return new Price(calculatedPrice.getValue());
    }

    @Override
    public String getEstimatedTime() {
        return realStrategy.getEstimatedTime();
    }

    private String buildCacheKey(Order order) {
        return realStrategy.getClass().getSimpleName()
                + "|order=" + order.getId()
                + "|region=" + order.getRegion()
                + "|weight=" + order.getTotalWeight().getValue()
                + "|ver=" + order.getItemsVersion();
    }

    public List<String> getLogs() {
        return Collections.unmodifiableList(logs);
    }

    public void clearCache() {
        cache.clear();
        logs.add("Кеш очищен, Для стратегии " + realStrategy.getName());
    }
}
