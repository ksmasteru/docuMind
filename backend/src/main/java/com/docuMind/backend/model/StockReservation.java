// THE PARTS AN INTERVENTION HOLDS (plan_notifications_registry_stock_signatures.md, §4): one row per part
// of its accepted devis that names a part of the store. Reserved when the client accepts the devis (step
// 11), taken out at step 13, given back when the intervention is cancelled.
package com.docuMind.backend.model;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import com.docuMind.backend.model.enums.ReservationStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "stock_reservation", indexes = {
    @Index(name = "idx_stock_reservation_intervention", columnList = "intervention_id, status"),
    // what is reserved of a part, all interventions together
    @Index(name = "idx_stock_reservation_part", columnList = "part_id, status")
})
public class StockReservation {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String partId;

    @Column(nullable = false)
    private String interventionId;

    @Column(nullable = false) // at least 1
    private int quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReservationStatus status = ReservationStatus.RESERVED;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column // when it was issued or released
    private Instant closedAt;

    protected StockReservation() {} // for JPA

    public StockReservation(String partId, String interventionId, int quantity)
    {
        this.partId = partId;
        this.interventionId = interventionId;
        this.quantity = quantity;
    }

    public String getId()                           { return id; }
    public String getPartId()                       { return partId; }
    public String getInterventionId()               { return interventionId; }
    public int getQuantity()                        { return quantity; }
    public ReservationStatus getStatus()            { return status; }
    public Instant getCreatedAt()                   { return createdAt; }
    public Instant getClosedAt()                    { return closedAt; }

    public void close(ReservationStatus status, Instant at)
    {
        this.status = status;
        this.closedAt = at;
    }
}
