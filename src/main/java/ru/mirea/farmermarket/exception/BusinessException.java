package ru.mirea.farmermarket.exception;

/**
 * Нарушение бизнес-правила (Business Exception).
 * Бросается сервисным слоем, когда операция противоречит правилам предметной области.
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int ruleNumber;

    public BusinessException(String message) {
        super(message);
        this.ruleNumber = 0;
    }

    public BusinessException(int ruleNumber, String message) {
        super(message);
        this.ruleNumber = ruleNumber;
    }

    /** Номер бизнес-правила (1..5), если он известен. 0 — правило не нумеровалось. */
    public int getRuleNumber() {
        return ruleNumber;
    }
}
