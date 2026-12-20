package ru.mirea.farmermarket.exception;

/**
 * Исключение предметной области: сущность не найдена в базе данных.
 * Наследуется от RuntimeException — checked/unchecked деление тоже тема к защите.
 */
public class EntityNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String entityName;
    private final Object key;

    public EntityNotFoundException(String entityName, Object key) {
        super(String.format("%s с идентификатором '%s' не найден(а) в базе данных",
                entityName, key));
        this.entityName = entityName;
        this.key = key;
    }

    public EntityNotFoundException(String message) {
        super(message);
        this.entityName = "Сущность";
        this.key = null;
    }

    public String getEntityName() {
        return entityName;
    }

    public Object getKey() {
        return key;
    }
}
