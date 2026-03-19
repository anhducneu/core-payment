package com.paymentgateway.settlement.repository;

import com.paymentgateway.settlement.entity.Outbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface OutboxRepository extends JpaRepository<Outbox, Long> {

    List<Outbox> findByStatusAndNextRetryAtBeforeOrderByCreatedAtAsc(
            String status, Instant before, Pageable pageable);
}
