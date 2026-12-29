package com.ecommerce.notification.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    Page<Notification> findAllByCustomerIdOrderByCreatedAtDesc(UUID customerId, Pageable pageable);
    Optional<Notification> findByIdAndCustomerId(UUID id, UUID customerId);
    List<Notification> findAllByStatus(NotificationStatus status);
}
