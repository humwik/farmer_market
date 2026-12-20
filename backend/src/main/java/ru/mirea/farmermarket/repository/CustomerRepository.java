package ru.mirea.farmermarket.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.farmermarket.domain.Customer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence gateway for customers (справочник покупателей). */
public interface CustomerRepository extends JpaRepository<Customer, Integer> {
    Optional<Customer> findByUuid(UUID uuid);
    Optional<Customer> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndUuidNot(String email, UUID uuid);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndUuidNot(String phone, UUID uuid);
    List<Customer> findAllByOrderByNameAsc();
    List<Customer> findByActiveTrueOrderByNameAsc();
}
