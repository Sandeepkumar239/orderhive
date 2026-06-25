package com.orderhive.order.repo;

import com.orderhive.order.domain.OutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxRepository extends JpaRepository<OutboxEvent, UUID> {

    @Query("""
           SELECT o FROM OutboxEvent o
            WHERE o.publishedAt IS NULL
            ORDER BY o.occurredAt ASC
           """)
    List<OutboxEvent> findUnpublished(Pageable pageable);
}
