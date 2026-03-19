package com.paymentgateway.wallet.repository;

import com.paymentgateway.wallet.entity.Outbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface OutboxRepository extends JpaRepository<Outbox, Long> {

    List<Outbox> findByStatusAndNextRetryAtBeforeOrderByCreatedAtAsc(
            String status, Instant before, Pageable pageable);

    Optional<Outbox> findBySagaId(String sagaId);
}
