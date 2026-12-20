package ru.mirea.farmermarket.filter;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.farmermarket.domain.Customer;
import ru.mirea.farmermarket.domain.CustomerOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Создаёт параметризованную JPA Specification из разобранного фильтра. */
public final class OrderSpecifications {
    private OrderSpecifications() { }

    public static Specification<CustomerOrder> from(OrderFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filter.archived() != null) predicates.add(cb.equal(root.get("archived"), filter.archived()));
            if (filter.status() != null) predicates.add(cb.equal(root.get("status"), filter.status()));
            if (filter.paid() != null) predicates.add(cb.equal(root.get("paid"), filter.paid()));
            if (filter.priority() != null) predicates.add(cb.equal(root.get("priority"), filter.priority()));
            if (filter.deliveryType() != null) predicates.add(cb.equal(root.get("deliveryType"), filter.deliveryType()));

            Join<CustomerOrder, Customer> customerJoin = root.join("customer", JoinType.LEFT);
            if (filter.customer() != null) {
                String like = "%" + escape(filter.customer()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(customerJoin.get("name")), like, '\\'),
                        cb.like(cb.lower(customerJoin.get("email")), like, '\\')));
            }
            if (filter.tag() != null) {
                Join<CustomerOrder, String> tagJoin = root.joinSet("tags", JoinType.LEFT);
                predicates.add(cb.equal(cb.lower(tagJoin), filter.tag().toLowerCase(Locale.ROOT)));
            }
            if (filter.freeText() != null && !filter.freeText().isBlank()) {
                String like = "%" + escape(filter.freeText()) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderNumber")), like, '\\'),
                        cb.like(cb.lower(root.get("comment")), like, '\\'),
                        cb.like(cb.lower(customerJoin.get("name")), like, '\\'),
                        cb.like(cb.lower(customerJoin.get("email")), like, '\\')));
            }
            filter.amounts().forEach(constraint -> predicates.add(switch (constraint.operator()) {
                case LT -> cb.lessThan(root.get("totalPrice"), constraint.value());
                case LTE -> cb.lessThanOrEqualTo(root.get("totalPrice"), constraint.value());
                case EQ -> cb.equal(root.get("totalPrice"), constraint.value());
                case GTE -> cb.greaterThanOrEqualTo(root.get("totalPrice"), constraint.value());
                case GT -> cb.greaterThan(root.get("totalPrice"), constraint.value());
            }));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String escape(String value) {
        return value.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
