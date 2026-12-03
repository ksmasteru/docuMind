// ONE SIGNATURE A PERSON DREW (plan_notifications_registry_stock_signatures.md, §6), in « Mon compte ».
// A new drawing adds a row and becomes the person's current one (User.signatureId); a row is never changed
// (@Immutable) nor deleted. What someone signs keeps the id of the row they had then (the report, the
// approval, the step), so drawing a new signature never changes what was signed before.
package com.docuMind.backend.model;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Immutable
@Table(name = "user_signature", indexes = @Index(name = "idx_user_signature_user", columnList = "user_email, created_at"))
public class UserSignature {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String userEmail;

    // the PNG, transparent around the strokes. bytea, not @Lob: on Postgres @Lob byte[] becomes a large
    // object (oid) that is not deleted with the row (ImageData)
    @Basic(fetch = FetchType.LAZY)
    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] image;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected UserSignature() {} // for JPA

    public UserSignature(String userEmail, byte[] image)
    {
        this.userEmail = userEmail;
        this.image = image;
    }

    public String getId()           { return id; }
    public String getUserEmail()    { return userEmail; }
    public byte[] getImage()        { return image; }
    public Instant getCreatedAt()   { return createdAt; }
}
