package com.ecommerce.inventory.application;

import com.ecommerce.inventory.api.dto.*;
import com.ecommerce.inventory.common.exception.BusinessException;
import com.ecommerce.inventory.common.exception.ResourceNotFoundException;
import com.ecommerce.inventory.domain.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventoryRepository;
    private final StockReservationRepository reservationRepository;
    private final InventoryAuditRepository auditRepository;
    private final OutboxEventRepository outboxRepository;

    public InventoryService(
            InventoryRepository inventoryRepository,
            StockReservationRepository reservationRepository,
            InventoryAuditRepository auditRepository,
            OutboxEventRepository outboxRepository) {
        this.inventoryRepository = inventoryRepository;
        this.reservationRepository = reservationRepository;
        this.auditRepository = auditRepository;
        this.outboxRepository = outboxRepository;
    }

    @Transactional
    public InventoryResponse createInventory(CreateInventoryRequest request, String actor) {
        if (inventoryRepository.existsById(request.productId())) {
            throw new BusinessException("Inventory record already exists for product", HttpStatus.CONFLICT);
        }
        int threshold = request.lowStockThreshold() != null ? request.lowStockThreshold() : 5;
        Inventory inv = new Inventory(request.productId(), request.totalQuantity(), threshold);
        inventoryRepository.save(inv);
        recordAudit(inv, "CREATE", request.totalQuantity(), null, actor);
        checkAndRecordLowStock(inv);
        return toInventoryResponse(inv);
    }

    @Transactional(readOnly = true)
    public InventoryResponse getInventory(UUID productId) {
        Inventory inv = inventoryRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product: " + productId));
        return toInventoryResponse(inv);
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> checkAvailability(List<UUID> productIds) {
        return inventoryRepository.findAllByProductIdIn(productIds).stream()
                .map(this::toInventoryResponse)
                .toList();
    }

    @Transactional
    public InventoryResponse addStock(UUID productId, int quantity, String reason, String actor) {
        if (quantity <= 0) {
            throw new BusinessException("Quantity to add must be > 0", HttpStatus.BAD_REQUEST);
        }
        Inventory inv = inventoryRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product: " + productId));
        inv.setTotalQuantity(inv.getTotalQuantity() + quantity);
        inventoryRepository.save(inv);
        recordAudit(inv, "ADD_STOCK", quantity, reason, actor);
        return toInventoryResponse(inv);
    }

    @Transactional
    public InventoryResponse updateStock(UUID productId, int newTotalQuantity, String reason, String actor) {
        Inventory inv = inventoryRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product: " + productId));
        if (newTotalQuantity < inv.getReservedQuantity()) {
            throw new BusinessException("Total quantity cannot be less than reserved quantity (" + inv.getReservedQuantity() + ")", HttpStatus.CONFLICT);
        }
        int delta = newTotalQuantity - inv.getTotalQuantity();
        inv.setTotalQuantity(newTotalQuantity);
        inventoryRepository.save(inv);
        recordAudit(inv, "SET_STOCK", delta, reason, actor);
        checkAndRecordLowStock(inv);
        return toInventoryResponse(inv);
    }

    @Transactional
    public InventoryResponse reduceStock(UUID productId, int quantity, String reason, String actor) {
        if (quantity <= 0) {
            throw new BusinessException("Quantity to reduce must be > 0", HttpStatus.BAD_REQUEST);
        }
        Inventory inv = inventoryRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product: " + productId));
        if (inv.getAvailableQuantity() < quantity) {
            throw new BusinessException("Insufficient available stock to reduce", HttpStatus.CONFLICT);
        }
        inv.setTotalQuantity(inv.getTotalQuantity() - quantity);
        inventoryRepository.save(inv);
        recordAudit(inv, "REDUCE_STOCK", -quantity, reason, actor);
        checkAndRecordLowStock(inv);
        return toInventoryResponse(inv);
    }

    /**
     * Atomically reserves all items in the batch for an order.
     * Idempotent by orderId: returns existing reservation if already reserved.
     * Locks inventory rows in sorted productId order to prevent deadlocks and overselling.
     */
    @Transactional
    public ReservationResponse reserveBatch(ReservationRequest request, String actor) {
        Optional<StockReservation> existing = reservationRepository.findByOrderId(request.orderId());
        if (existing.isPresent()) {
            StockReservation res = existing.get();
            if (res.getStatus() == ReservationStatus.RESERVED) {
                return toReservationResponse(res);
            }
            throw new BusinessException("Reservation for order already exists in state: " + res.getStatus(), HttpStatus.CONFLICT);
        }

        // Aggregate duplicate productIds and sort by productId to avoid deadlocks
        Map<UUID, Integer> requestedByProduct = new TreeMap<>();
        for (var item : request.items()) {
            requestedByProduct.merge(item.productId(), item.quantity(), Integer::sum);
        }

        Instant expiresAt = request.expiresAt() != null
                ? request.expiresAt()
                : Instant.now().plusSeconds(900);

        StockReservation reservation = new StockReservation(
                UUID.randomUUID(),
                request.orderId(),
                ReservationStatus.RESERVED,
                expiresAt
        );

        for (Map.Entry<UUID, Integer> entry : requestedByProduct.entrySet()) {
            UUID productId = entry.getKey();
            int qty = entry.getValue();

            Inventory inv = inventoryRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory not found for product: " + productId));

            if (inv.getAvailableQuantity() < qty) {
                throw new BusinessException(
                        "Insufficient stock for product " + productId + ": available=" + inv.getAvailableQuantity() + ", requested=" + qty,
                        HttpStatus.CONFLICT);
            }

            inv.setReservedQuantity(inv.getReservedQuantity() + qty);
            inventoryRepository.save(inv);

            reservation.addItem(new StockReservationItem(UUID.randomUUID(), reservation, productId, qty));
            recordAudit(inv, "RESERVE", -qty, request.orderId().toString(), actor);
            checkAndRecordLowStock(inv);
        }

        reservationRepository.save(reservation);
        log.info("Reserved stock batch reservationId={} orderId={} items={}",
                reservation.getId(), reservation.getOrderId(), reservation.getItems().size());
        return toReservationResponse(reservation);
    }

    /**
     * Idempotently releases a reservation by reservationId or orderId.
     */
    @Transactional
    public ReservationResponse releaseReservation(UUID idOrOrderId, String actor) {
        StockReservation reservation = reservationRepository.findById(idOrOrderId)
                .or(() -> reservationRepository.findByOrderId(idOrOrderId))
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + idOrOrderId));

        if (reservation.getStatus() == ReservationStatus.RELEASED || reservation.getStatus() == ReservationStatus.EXPIRED) {
            return toReservationResponse(reservation);
        }
        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            throw new BusinessException("Cannot release an already confirmed reservation", HttpStatus.CONFLICT);
        }

        List<StockReservationItem> sortedItems = reservation.getItems().stream()
                .sorted(Comparator.comparing(StockReservationItem::getProductId))
                .toList();

        for (StockReservationItem item : sortedItems) {
            Inventory inv = inventoryRepository.findByIdForUpdate(item.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory not found: " + item.getProductId()));
            inv.setReservedQuantity(Math.max(0, inv.getReservedQuantity() - item.getQuantity()));
            inventoryRepository.save(inv);
            recordAudit(inv, "RELEASE", item.getQuantity(), reservation.getOrderId().toString(), actor);
        }

        reservation.setStatus(ReservationStatus.RELEASED);
        reservationRepository.save(reservation);
        log.info("Released reservationId={} orderId={}", reservation.getId(), reservation.getOrderId());
        return toReservationResponse(reservation);
    }

    @Transactional
    public ReservationResponse confirmReservation(UUID idOrOrderId, String actor) {
        StockReservation reservation = reservationRepository.findById(idOrOrderId)
                .or(() -> reservationRepository.findByOrderId(idOrOrderId))
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found: " + idOrOrderId));

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            return toReservationResponse(reservation);
        }
        if (reservation.getStatus() != ReservationStatus.RESERVED) {
            throw new BusinessException("Cannot confirm reservation in state: " + reservation.getStatus(), HttpStatus.CONFLICT);
        }

        List<StockReservationItem> sortedItems = reservation.getItems().stream()
                .sorted(Comparator.comparing(StockReservationItem::getProductId))
                .toList();

        for (StockReservationItem item : sortedItems) {
            Inventory inv = inventoryRepository.findByIdForUpdate(item.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory not found: " + item.getProductId()));
            inv.setReservedQuantity(Math.max(0, inv.getReservedQuantity() - item.getQuantity()));
            inv.setTotalQuantity(Math.max(0, inv.getTotalQuantity() - item.getQuantity()));
            inventoryRepository.save(inv);
            recordAudit(inv, "CONFIRM", -item.getQuantity(), reservation.getOrderId().toString(), actor);
        }

        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservationRepository.save(reservation);
        return toReservationResponse(reservation);
    }

    @Transactional(readOnly = true)
    public List<InventoryAuditResponse> getAuditHistory(UUID productId) {
        return auditRepository.findAllByProductIdOrderByCreatedAtDesc(productId).stream()
                .map(a -> new InventoryAuditResponse(
                        a.getId(), a.getProductId(), a.getAction(), a.getQuantityDelta(),
                        a.getTotalAfter(), a.getReservedAfter(), a.getReferenceId(),
                        a.getActor(), a.getCreatedAt()))
                .toList();
    }

    private void recordAudit(Inventory inv, String action, int delta, String ref, String actor) {
        auditRepository.save(new InventoryAudit(
                UUID.randomUUID(),
                inv.getProductId(),
                action,
                delta,
                inv.getTotalQuantity(),
                inv.getReservedQuantity(),
                ref,
                actor
        ));
    }

    private void checkAndRecordLowStock(Inventory inv) {
        if (inv.isLowStock()) {
            String payload = """
                    {"productId":"%s","availableQuantity":%d,"lowStockThreshold":%d}
                    """.formatted(inv.getProductId(), inv.getAvailableQuantity(), inv.getLowStockThreshold()).trim();
            outboxRepository.save(new OutboxEvent(
                    UUID.randomUUID(),
                    "Inventory",
                    inv.getProductId().toString(),
                    "inventory.low_stock",
                    payload
            ));
            log.warn("Low stock alert productId={} available={}", inv.getProductId(), inv.getAvailableQuantity());
        }
    }

    private InventoryResponse toInventoryResponse(Inventory i) {
        int available = i.getAvailableQuantity();
        return new InventoryResponse(
                i.getProductId(),
                i.getTotalQuantity(),
                i.getReservedQuantity(),
                available,
                i.getLowStockThreshold(),
                available > 0,
                i.isLowStock(),
                i.getUpdatedAt()
        );
    }

    private ReservationResponse toReservationResponse(StockReservation r) {
        List<ReservationResponse.ReservationItemResponse> items = r.getItems().stream()
                .map(i -> new ReservationResponse.ReservationItemResponse(i.getProductId(), i.getQuantity()))
                .toList();
        return new ReservationResponse(
                r.getId(), r.getOrderId(), r.getStatus(), r.getExpiresAt(), items, r.getCreatedAt()
        );
    }
}
