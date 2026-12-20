package ru.mirea.farmermarket.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Покупатель фермерского рынка — справочная сущность.
 *
 * <p>Таблица customers создана в КР1. Поле uuid добавлено миграцией и служит публичным
 * идентификатором в REST API. Покупатель отключается флагом active, физически удалить его
 * нельзя, пока есть заказы (внешний ключ ON DELETE RESTRICT).</p>
 */
@Entity
@Table(name = "customers")
public class Customer extends AuditedVersionedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true)
    private UUID uuid;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 20)
    private String phone;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false)
    private boolean active = true;

    protected Customer() {
    }

    public Customer(UUID uuid, String name, String phone, String email) {
        this.uuid = uuid;
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    public Integer getId() { return id; }
    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
