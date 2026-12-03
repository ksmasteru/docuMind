// A CLIENT OF PHOVA (plan_notifications_registry_stock_signatures.md, §3): the company whose pumps PHOVA
// maintains or repairs. Its number is the « numéro client » Sales gives it; it goes on the
// intervention's file and its final dossier. Kept by Sales (and the manager); never deleted: an old
// client is archived (active = false), so the interventions that name it keep it.
package com.docuMind.backend.model;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "client", indexes = @Index(name = "idx_client_name", columnList = "name"))
public class Client {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, unique = true, length = 32) // the « numéro client », typed by Sales: "CL-0042"
    private String number;

    @Column(nullable = false) // "OCP Jorf Lasfar"
    private String name;

    @Column
    private String contactName;

    @Column(length = 64)
    private String phone;

    @Column
    private String email;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean active = true;

    @Column(nullable = false) // who created it
    private String createdBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    protected Client() {} // for JPA

    public Client(String number, String name, String createdBy)
    {
        this.number = number;
        this.name = name;
        this.createdBy = createdBy;
    }

    public String getId()                       { return id; }
    public String getNumber()                   { return number; }
    public void setNumber(String number)        { this.number = number; }
    public String getName()                     { return name; }
    public void setName(String name)            { this.name = name; }
    public String getContactName()              { return contactName; }
    public void setContactName(String v)        { this.contactName = v; }
    public String getPhone()                    { return phone; }
    public void setPhone(String phone)          { this.phone = phone; }
    public String getEmail()                    { return email; }
    public void setEmail(String email)          { this.email = email; }
    public String getAddress()                  { return address; }
    public void setAddress(String address)      { this.address = address; }
    public String getNotes()                    { return notes; }
    public void setNotes(String notes)          { this.notes = notes; }
    public boolean isActive()                   { return active; }
    public void setActive(boolean active)       { this.active = active; }
    public String getCreatedBy()                { return createdBy; }
    public Instant getCreatedAt()               { return createdAt; }
    public Instant getUpdatedAt()               { return updatedAt; }
}
