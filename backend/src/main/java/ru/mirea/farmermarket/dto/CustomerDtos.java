package ru.mirea.farmermarket.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/** DTO-контракты справочника покупателей. */
public final class CustomerDtos {
    private CustomerDtos() {
    }

    public record CustomerRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 20)
            @Pattern(regexp = "^\\+7-\\d{3}-\\d{3}-\\d{2}-\\d{2}$", message = "некорректный телефон") String phone,
            @NotBlank @Email @Size(max = 100) String email,
            Boolean active,
            Long version) {
    }

    public record CustomerResponse(
            UUID id,
            String name,
            String phone,
            String email,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }
}
