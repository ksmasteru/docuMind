// ONE PUMP, ONE MACHINE (plan_notifications_registry_stock_signatures.md, §3), not to be mixed up with
// PumpModel, the model (OTW, PHB3…) and its manuals. Its id is the equipment code everyone already
// types: the alerts' pumpId, the tasks' and interventions' equipmentId ("PHB3-J-07"). So the link to
// them is by that code, and a task may still name a pump nobody registered yet (the simulated twin's).
package com.docuMind.backend.model;

import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.docuMind.backend.model.enums.PumpType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "pump", indexes = @Index(name = "idx_pump_client", columnList = "client_id"))
public class Pump {
    // the equipment code, in capitals, as the alerts and tasks write it; it can't be changed afterwards
    @Id
    @Column(length = 64)
    private String id;

    @Enumerated(EnumType.STRING)
    @Column(length = 16) // null when not known yet
    private PumpType model;

    @Column(length = 64)
    private String serialNumber;

    @Column // where it runs: "Jorf", "Safi", or the client's site
    private String site;

    @Column // the Client it belongs to, null when not known
    private String clientId;

    @Column
    private LocalDate installedOn;

    @Column // as last read on the pump's counter, typed by hand until the twin sends it
    private Integer runningHours;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false)
    private String createdBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected Pump() {} // for JPA

    public Pump(String id, String createdBy)
    {
        this.id = id;
        this.createdBy = createdBy;
    }

    public String getId()                           { return id; }
    public PumpType getModel()                      { return model; }
    public void setModel(PumpType model)            { this.model = model; }
    public String getSerialNumber()                 { return serialNumber; }
    public void setSerialNumber(String v)           { this.serialNumber = v; }
    public String getSite()                         { return site; }
    public void setSite(String site)                { this.site = site; }
    public String getClientId()                     { return clientId; }
    public void setClientId(String clientId)        { this.clientId = clientId; }
    public LocalDate getInstalledOn()               { return installedOn; }
    public void setInstalledOn(LocalDate v)         { this.installedOn = v; }
    public Integer getRunningHours()                { return runningHours; }
    public void setRunningHours(Integer v)          { this.runningHours = v; }
    public String getNotes()                        { return notes; }
    public void setNotes(String notes)              { this.notes = notes; }
    public String getCreatedBy()                    { return createdBy; }
    public Instant getCreatedAt()                   { return createdAt; }
    public Instant getUpdatedAt()                   { return updatedAt; }
}
