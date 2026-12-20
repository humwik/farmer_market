package ru.mirea.farmermarket.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.farmermarket.domain.OrderNote;

import java.util.List;
import java.util.UUID;

/** Persistence gateway for order notes. */
public interface OrderNoteRepository extends JpaRepository<OrderNote, UUID> {
    List<OrderNote> findByOrderUuidOrderByPinnedDescCreatedAtDesc(UUID orderUuid);
}
