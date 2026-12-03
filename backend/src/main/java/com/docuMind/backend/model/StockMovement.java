// ONE CHANGE OF WHAT IS ON HAND (plan_notifications_registry_stock_signatures.md, §4): a receipt, a
// taking out for an intervention (step 13), an inventory count. Rows are only ever added: @Immutable
// makes Hibernate ignore any update. quantity is the change (+ / −), quantityAfter what was left.
package com.docuMind.backend.model;

import java.time.Instant;

import org.hibernate.annotations.Immutable;

import com.docuMind.backend.model.enums.StockMovementType;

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
@Immutable
@Table(name = "stock_movement", indexes = @Index(name = "idx_stock_movement_part", columnList = "part_id, occurred_at"))
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String partId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StockMovementType type;

    @Column(nullable = false) // the change: +5 received, −2 taken out
    private int quantity;

    @Column(nullable = false) // on hand after it
    private int quantityAfter;

    @Column // ISSUE: the intervention the parts went to
    private String interventionId;

    @Column(nullable = false)
    private String actorEmail;

    @Column(columnDefinition = "TEXT") // the delivery note, why the count differed…
    private String comment;

    @Column(nullable = false)
    private Instant occurredAt;

    protected StockMovement() {} // for JPA

    public StockMovement(String partId, StockMovementType type, int quantity, int quantityAfter,
                         String interventionId, String actorEmail, String comment, Instant occurredAt)
    {
        this.partId = partId;
        this.type = type;
        this.quantity = quantity;
        this.quantityAfter = quantityAfter;
        this.interventionId = interventionId;
        this.actorEmail = actorEmail;
        this.comment = comment;
        this.occurredAt = occurredAt;
    }

    public String getId()                   { return id; }
    public String getPartId()               { return partId; }
    public StockMovementType getType()      { return type; }
    public int getQuantity()                { return quantity; }
    public int getQuantityAfter()           { return quantityAfter; }
    public String getInterventionId()       { return interventionId; }
    public String getActorEmail()           { return actorEmail; }
    public String getComment()              { return comment; }
    public Instant getOccurredAt()          { return occurredAt; }
}
