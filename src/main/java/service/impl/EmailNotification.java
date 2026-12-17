package service.impl;
import service.NotificationService;

public class EmailNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        /*if (recipient.matches("[A-Za-zА-Яа-я0-9+_.-]+@(.+)$")) {
            System.out.printf("[EMAIL] На адрес <%s> отправлено письмо: %s%n", recipient, message);
        } else {
            System.out.println("[Система] Неверный адрес электронной почты");
        }*/

        System.out.println("[" + Thread.currentThread().getName() + "] Начинаем отправку чека...");
        try {
            Thread.sleep(3000); // Имитация долгой сетевой отправки (2 секунды)
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("[" + Thread.currentThread().getName() + "] Чек успешно отправлен!");
    }
}
