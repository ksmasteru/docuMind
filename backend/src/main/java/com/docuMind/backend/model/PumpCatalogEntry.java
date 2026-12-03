// ONE PUMP OF THE LIST of manufacturers and types offered in the expertise report's « Informations générales »
// (plan_liste_pompes.md): PHOVA's list (liste_des_pompes.xlsx, catalog/pompes.csv) as a starting point, and every
// manufacturer or type a manager entered since. Not a pump of the fleet (Pump), nor a PHOVA model (PumpModel).
package com.docuMind.backend.model;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "pump_catalog")
public class PumpCatalogEntry {

    // where a row comes from: PHOVA's list, or a manager who entered it
    public static final String FROM_LIST = "LISTE_PHOVA";
    public static final String FROM_MANAGER = "MANAGER";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    // as shown: « FLOWSERVE », « Sulzer / Ensival »; "" for a type entered without its manufacturer
    @Column(nullable = false, length = 120)
    private String manufacturer;

    // as written: « LC250-430 », « 3K125-80-315-OP »; "" for a manufacturer entered without a type
    @Column(nullable = false, length = 160)
    private String type;

    // the manufacturer and the type in lower case, spaces collapsed: one row each, whatever the spelling
    @Column(nullable = false, unique = true, length = 290)
    private String entryKey;

    @Column(nullable = false, length = 16)
    private String source;

    // the manager who entered it; null for PHOVA's list
    @Column
    private String createdBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public PumpCatalogEntry() {}

    public PumpCatalogEntry(String manufacturer, String type, String entryKey, String source, String createdBy)
    {
        this.manufacturer = manufacturer;
        this.type = type;
        this.entryKey = entryKey;
        this.source = source;
        this.createdBy = createdBy;
    }

    public String getId()               { return id; }
    public String getManufacturer()     { return manufacturer; }
    public String getType()             { return type; }
    public String getEntryKey()         { return entryKey; }
    public String getSource()           { return source; }
    public String getCreatedBy()        { return createdBy; }
    public Instant getCreatedAt()       { return createdAt; }
}
