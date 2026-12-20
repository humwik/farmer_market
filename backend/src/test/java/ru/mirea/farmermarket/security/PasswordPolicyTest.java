package ru.mirea.farmermarket.security;

import org.junit.jupiter.api.Test;
import ru.mirea.farmermarket.error.BadRequestException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Проверяет минимальную серверную политику паролей. */
class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsStrongPassword() {
        assertThatCode(() -> policy.validate("Correct-Horse-2026!", "manager@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPasswordContainingLogin() {
        assertThatThrownBy(() -> policy.validate("Manager-Strong-2026!", "manager@example.com"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void rejectsShortPassword() {
        assertThatThrownBy(() -> policy.validate("Short-1!", "manager@example.com"))
                .isInstanceOf(BadRequestException.class);
    }
}
