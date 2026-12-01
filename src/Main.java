import delivery.CourierDelivery;
import delivery.DeliveryProxy;
import delivery.PickupDelivery;
import delivery.PostDelivery;
import discount.CashbackDiscount;
import discount.FreeDeliveryDiscount;
import discount.GiftDiscount;
import discount.PrecentageDiscount;
import model.attributes.Price;
import model.attributes.Quantity;
import model.attributes.Weight;
import model.products.Laptop;
import model.products.Product;
import model.products.Smartphone;
import model.products.Tshirt;
import order.Order;
import order.OrderEvent;
import order.OrderItem;
import order.OrderManager;
import order.OrderObserver;
import storage.Warehouse;

public class Main {

    static class AuditLoggerObserver implements OrderObserver {
        @Override
        public void onOrderChanged(OrderEvent event) {
            System.out.println("  [AuditLogger] " + event);
        }
    }

    public static void main(String[] args) {

        // Заполним склад
        Warehouse warehouse = new Warehouse(20);
        Product laptop = new Laptop("Ноутбук MacBook Pro", new Price(120_000), new Quantity(10), new Weight(2000));
        Product phone = new Smartphone("Смартфон Galaxy S24", new Price(70_000), new Quantity(15), new Weight(200));
        Product heavyServer = new Laptop("Рабочая станция Pro", new Price(150_000), new Quantity(5), new Weight(11_000));
        Product giftTshirt = new Tshirt("Фирменная футболка", new Price(1500), new Quantity(30), new Weight(200));

        warehouse.addProduct(laptop);
        warehouse.addProduct(phone);
        warehouse.addProduct(heavyServer);
        warehouse.addProduct(giftTshirt);

        OrderManager orderManager = new OrderManager();
        OrderObserver auditObserver = new AuditLoggerObserver();


        System.out.println("Изоляция заказа от изменений на складе:");
        Product catalogLaptop = warehouse.findById(laptop.getId());
        Order order1 = orderManager.createOrder("ivanov", "Москва");
        order1.addObserver(auditObserver);
        order1.addItem(catalogLaptop, 2);

        System.out.println("Остаток ноутбуков на складе: " + catalogLaptop.getQuantity());
        System.out.println("Сумма товаров в заказе до переоценки каталога: " + order1.getItemsSubtotal());

        // изменим цену после добаваления в заказ
        catalogLaptop.setPrice(new Price(150_000));
        System.out.println("Новая цена ноутбука на складе: " + catalogLaptop.getPrice());
        System.out.println("Сумма товаров в заказе: " + order1.getItemsSubtotal());
        System.out.println();


        System.out.println("Применение всех 4 стратегий акций");
        DeliveryProxy courierProxy = new DeliveryProxy(new CourierDelivery());
        order1.setDelivery(courierProxy);

        order1.applyDiscount(new PrecentageDiscount(10));
        order1.applyDiscount(new FreeDeliveryDiscount(50_000));
        order1.applyDiscount(new GiftDiscount(giftTshirt, 30_000));
        order1.applyDiscount(new CashbackDiscount(5));

        System.out.println("Позиции заказа №1:");
        for (OrderItem item : order1.getItems()) {
            System.out.println("  * " + item);
        }
        System.out.println("Скидка на товары: " + order1.getItemsDiscountAmount() + " руб.");
        System.out.println("Стоимость доставки: " + order1.getDeliveryCost());
        System.out.println("Итого к оплате: " + order1.getFinalTotal());
        System.out.println("Бонусы клиента ДО оплаты: " + orderManager.getCustomerBonusBalance("ivanov"));

        order1.pay();
        System.out.println("Бонусы клиента ПОСЛЕ оплаты: " + orderManager.getCustomerBonusBalance("ivanov"));
        System.out.println();


        System.out.println("Работа DeliveryProxy (кеш + проверка веса)");
        Order order2 = orderManager.createOrder("petrov", "Санкт-Петербург");
        order2.addItem(phone, 2);

        DeliveryProxy postProxy = new DeliveryProxy(new PostDelivery());
        order2.setDelivery(postProxy);

        System.out.println("1 расчет почты: " + order2.getDeliveryCost());
        System.out.println("2 расчет почты: " + order2.getDeliveryCost());


        order2.addItem(heavyServer, 1);
        System.out.println("Новый вес заказа №2: " + order2.getTotalWeight());
        try {
            System.out.println("3 расчет почты после перевеса: " + order2.getDeliveryCost());
        } catch (IllegalStateException e) {
            System.out.println("Прокси заблокировал расчет: " + e.getMessage());
        }

        //переключим на самовывоз
        order2.setDelivery(new DeliveryProxy(new PickupDelivery()));
        System.out.println("Переключили на самовывоз: " + order2.getDeliveryCost());

        System.out.println("Журнал операций PostProxy:");
        for (String log : postProxy.getLogs()) {
            System.out.println("  " + log);
        }
        System.out.println();


        System.out.println("Наблюдатель и защита от повторных действий");
        order1.pay();
        order1.ship();
        order1.deliver();

        try {
            order1.addItem(phone, 1); //изменим завершенный заказ
        } catch (IllegalStateException e) {
            System.out.println("Защита сработала: " + e.getMessage());
        }
        System.out.println("Общая выручка магазина в OrderManager: " + orderManager.getTotalRevenue() + " руб.");
        System.out.println();

        System.out.println("Контроль лимита активных заказов (макс. 5)");
        String vipCustomer = "vip_user";
        Order firstVipOrder = null;
        for (int i = 1; i <= 5; i++) {
            Order o = orderManager.createOrder(vipCustomer, "Монако");
            o.addItem(phone, 1);
            o.setDelivery(new PickupDelivery());
            if (i == 1) {
                firstVipOrder = o;
            }
        }
        System.out.println("Активных заказов у " + vipCustomer + ": " + orderManager.getActiveOrdersCount(vipCustomer));

        try {
            orderManager.createOrder(vipCustomer, "Монако");
        } catch (IllegalStateException e) {
            System.out.println("при 6-м заказе: " + e.getMessage());
        }

        // Отменим 1-й заказ, а значит слот освободится
        firstVipOrder.cancel();
        System.out.println("После отмены 1-го заказа активных заказов: " + orderManager.getActiveOrdersCount(vipCustomer));

        Order newVipOrder = orderManager.createOrder(vipCustomer, "Монако");
        System.out.println("Новый заказ успешно создан: " + newVipOrder.getId());


    }
}
