package ru.mirea.farmermarket.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.farmermarket.dto.AnalyticsDtos.AnalyticsResponse;
import ru.mirea.farmermarket.dto.AnalyticsDtos.NamedCount;
import ru.mirea.farmermarket.repository.OrderRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** Формирует компактную аналитическую сводку на стороне базы. */
@Service
public class AnalyticsService {
    private final OrderRepository orders;

    public AnalyticsService(OrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse summary() {
        long total = orders.count();
        long active = orders.countByArchivedFalse();
        long archived = orders.countByArchivedTrue();
        long paid = orders.countByArchivedFalseAndPaidTrue();
        Number average = orders.averageTotalForActive();
        BigDecimal averageTotal = average == null
                ? null
                : BigDecimal.valueOf(average.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        return new AnalyticsResponse(total, active, archived, paid, averageTotal,
                map(orders.countActiveByCustomer()), map(orders.countActiveByStatus()), map(orders.countActiveByPriority()));
    }

    private static List<NamedCount> map(List<Object[]> rows) {
        return rows.stream().map(row -> new NamedCount(String.valueOf(row[0]), ((Number) row[1]).longValue())).toList();
    }
}
