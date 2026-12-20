package ru.mirea.farmermarket.android.util;

import org.junit.Test;

import java.math.BigDecimal;
import java.util.EnumSet;

import ru.mirea.farmermarket.android.model.ApiModels;

import static org.junit.Assert.assertEquals;

/** Проверяет локализацию текущего backend-контракта. */
public class UiTextTest {
    @Test
    public void localizesRoles() {
        assertEquals("Администратор", UiText.role(ApiModels.Role.ADMIN));
        assertEquals("Менеджер", UiText.role(ApiModels.Role.MANAGER));
        assertEquals("Наблюдатель", UiText.role(ApiModels.Role.VIEWER));
        assertEquals("Менеджер, Администратор",
                UiText.roles(EnumSet.of(ApiModels.Role.ADMIN, ApiModels.Role.MANAGER)));
    }

    @Test
    public void localizesPriorityAndStatus() {
        assertEquals("Не применяется", UiText.priority(ApiModels.PriorityLevel.NOT_APPLICABLE));
        assertEquals("Срочный", UiText.priority(ApiModels.PriorityLevel.URGENT));
        assertEquals("Подтверждён", UiText.orderStatus(ApiModels.OrderStatus.CONFIRMED));
        assertEquals("Завершён", UiText.orderStatus(ApiModels.OrderStatus.COMPLETED));
    }

    @Test
    public void formatsMoneyInRubles() {
        assertEquals("68 500,00 ₽", UiText.money(new BigDecimal("68500.00")));
        assertEquals("1 250,50 ₽", UiText.money(new BigDecimal("1250.5")));
    }
}
