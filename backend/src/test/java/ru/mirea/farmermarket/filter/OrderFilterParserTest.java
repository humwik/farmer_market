package ru.mirea.farmermarket.filter;

import org.junit.jupiter.api.Test;
import ru.mirea.farmermarket.domain.DeliveryType;
import ru.mirea.farmermarket.domain.OrderStatus;
import ru.mirea.farmermarket.domain.PriorityLevel;
import ru.mirea.farmermarket.error.BadRequestException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Проверяет русские и английские команды умного фильтра заказов. */
class OrderFilterParserTest {
    private final OrderFilterParser parser = new OrderFilterParser();

    @Test
    void parsesMixedSmartQuery() {
        OrderFilter result = parser.parse("Иванов покупатель:Иванов статус:подтвержден оплачен:нет приоритет:высокий сумма>=1000,5 тег:срочно");
        assertThat(result.freeText()).isEqualTo("Иванов");
        assertThat(result.customer()).isEqualTo("Иванов");
        assertThat(result.status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(result.paid()).isFalse();
        assertThat(result.priority()).isEqualTo(PriorityLevel.HIGH);
        assertThat(result.tag()).isEqualTo("срочно");
        assertThat(result.archived()).isFalse();
        assertThat(result.amounts())
                .containsExactly(new OrderFilter.AmountConstraint(OrderFilter.Operator.GTE, new BigDecimal("1000.5")));
    }

    @Test
    void supportsQuotedFreeTextDeliveryAndAllArchiveState() {
        OrderFilter result = parser.parse("\"Волкова Мария\" delivery:courier архив:все");
        assertThat(result.freeText()).isEqualTo("Волкова Мария");
        assertThat(result.deliveryType()).isEqualTo(DeliveryType.COURIER);
        assertThat(result.archived()).isNull();
    }

    @Test
    void rejectsUnknownStatusAndOutOfRangeAmount() {
        assertThatThrownBy(() -> parser.parse("статус:неизвестно")).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> parser.parse("сумма>2000000")).isInstanceOf(BadRequestException.class);
    }
}
