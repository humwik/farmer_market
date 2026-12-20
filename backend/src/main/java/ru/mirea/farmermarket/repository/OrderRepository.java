package ru.mirea.farmermarket.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.farmermarket.domain.CustomerOrder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence gateway for customer orders, smart specifications and compact analytics. */
public interface OrderRepository extends JpaRepository<CustomerOrder, Integer>, JpaSpecificationExecutor<CustomerOrder> {
    Optional<CustomerOrder> findByUuid(UUID uuid);
    Optional<CustomerOrder> findByOrderNumberIgnoreCase(String orderNumber);
    boolean existsByOrderNumberIgnoreCaseAndUuidNot(String orderNumber, UUID uuid);
    long countByArchivedFalse();
    long countByArchivedTrue();
    long countByArchivedFalseAndPaidTrue();

    @Query("select avg(o.totalPrice) from CustomerOrder o where o.archived = false")
    Double averageTotalForActive();

    @Query("select c.name, count(o) from CustomerOrder o join o.customer c where o.archived = false " +
           "group by c.name order by count(o) desc")
    List<Object[]> countActiveByCustomer();

    @Query("select o.status, count(o) from CustomerOrder o where o.archived = false group by o.status order by count(o) desc")
    List<Object[]> countActiveByStatus();

    @Query("select o.priority, count(o) from CustomerOrder o where o.archived = false group by o.priority order by count(o) desc")
    List<Object[]> countActiveByPriority();
}
