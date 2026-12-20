package ru.mirea.farmermarket.model;

import java.util.Objects;

/**
 * Сущность «Покупатель» (таблица customers).
 */
public class Customer {

    private int id;
    private String name;
    private String phone;
    private String email;

    /** Конструктор для чтения из базы данных. */
    public Customer(int id, String name, String phone, String email) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    /** Конструктор для вставки новой записи (id присвоит PostgreSQL). */
    public Customer(String name, String phone, String email) {
        this(-1, name, phone, email);
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Customer)) {
            return false;
        }
        Customer customer = (Customer) o;
        return id == customer.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("Customer{id=%d, name='%s', phone='%s', email='%s'}",
                id, name, phone, email);
    }
}
