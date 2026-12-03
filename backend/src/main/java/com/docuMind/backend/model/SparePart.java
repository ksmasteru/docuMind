// ONE SPARE PART OF THE STORE (plan_notifications_registry_stock_signatures.md, §4): its reference, how
// many are on hand, the minimum under which the storekeeper is warned, where it is kept and its price
// (it fills the devis). What is on hand only changes through a StockMovement (StockService), so its
// history explains every number. What interventions hold is in StockReservation:
// available = on hand − reserved.
package com.docuMind.backend.model;

import java.math.BigDecimal;
import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "spare_part")
public class SparePart {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, unique = true, length = 64) // "6309-2RS", the supplier's or PHOVA's
    private String reference;

    @Column(nullable = false) // "Roulement 6309"
    private String designation;

    @Column(nullable = false, length = 16) // "pièce", "m", "kg", "jeu"
    private String unit = "pièce";

    @Column(nullable = false)
    private int quantityOnHand = 0;

    @Column(nullable = false) // warned when what is available falls to it or below; 0: only when none is left
    private int minQuantity = 0;

    @Column // "Rayon B, étagère 3"
    private String location;

    @Column(precision = 12, scale = 2) // MAD per unit, HT; fills the devis line. null: not known
    private BigDecimal unitPrice;

    @Column(nullable = false, columnDefinition = "boolean default true") // false: no longer offered in the devis
    private boolean active = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected SparePart() {} // for JPA

    public SparePart(String reference, String designation)
    {
        this.reference = reference;
        this.designation = designation;
    }

    public String getId()                           { return id; }
    public String getReference()                    { return reference; }
    public void setReference(String reference)      { this.reference = reference; }
    public String getDesignation()                  { return designation; }
    public void setDesignation(String designation)  { this.designation = designation; }
    public String getUnit()                         { return unit; }
    public void setUnit(String unit)                { this.unit = unit; }
    public int getQuantityOnHand()                  { return quantityOnHand; }
    // only StockService, with the movement that explains it
    public void setQuantityOnHand(int quantity)     { this.quantityOnHand = quantity; }
    public int getMinQuantity()                     { return minQuantity; }
    public void setMinQuantity(int minQuantity)     { this.minQuantity = minQuantity; }
    public String getLocation()                     { return location; }
    public void setLocation(String location)        { this.location = location; }
    public BigDecimal getUnitPrice()                { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice)  { this.unitPrice = unitPrice; }
    public boolean isActive()                       { return active; }
    public void setActive(boolean active)           { this.active = active; }
    public Instant getCreatedAt()                   { return createdAt; }
    public Instant getUpdatedAt()                   { return updatedAt; }
}
