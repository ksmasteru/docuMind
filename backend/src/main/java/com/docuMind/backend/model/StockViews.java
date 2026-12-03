package com.docuMind.backend.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.docuMind.backend.model.enums.StockMovementType;

// what the Magasin page and the workshop's steps 12–13 read (StockService)
public final class StockViews {
    private StockViews() {}

    // reserved: held by interventions; available = on hand − reserved; low: available at the minimum or under
    public record PartView(String id, String reference, String designation, String unit, int quantityOnHand,
                           int reserved, int available, int minQuantity, boolean low, String location,
                           BigDecimal unitPrice, boolean active, Instant updatedAt)
    {
        public static PartView of(SparePart p, int reserved)
        {
            int available = p.getQuantityOnHand() - reserved;
            return new PartView(p.getId(), p.getReference(), p.getDesignation(), p.getUnit(), p.getQuantityOnHand(),
                    reserved, available, p.getMinQuantity(), available <= p.getMinQuantity(), p.getLocation(),
                    p.getUnitPrice(), p.isActive(), p.getUpdatedAt());
        }
    }

    // interventionNumber: "AT-00012" for a taking out, null otherwise
    public record MovementView(String id, StockMovementType type, int quantity, int quantityAfter,
                               String interventionId, String interventionNumber, String actorEmail,
                               String comment, Instant occurredAt) {}

    // one part an intervention needs, for steps 12–13:
    //   status   PLANNED (in the devis, not reserved yet: before step 11, or an intervention older than the
    //            stock) · RESERVED · ISSUED · RELEASED
    //   short    on hand is less than needed: step 13 can't be validated
    public record PartLine(String partId, String reference, String designation, String unit, int quantity,
                           String status, int onHand, int reservedElsewhere, boolean isShort, String location) {}

    // a devis line typed freely: not in the store, handled by hand
    public record FreeLine(String designation, int quantity) {}

    // shortage: a line still to take out is short (RESERVED or PLANNED)
    public record InterventionParts(List<PartLine> parts, List<FreeLine> outsideStock, boolean shortage) {}
}
