package com.docuMind.backend.model.enums;

// what changed the quantity on hand of a spare part (StockMovement). All declared now, like UserRole
public enum StockMovementType {
    RECEIPT,     // parts received into the store (+)
    ISSUE,       // parts taken out for an intervention, step 13 « Sortie des pièces » (−)
    ADJUSTMENT   // the count of an inventory replaced the quantity (±)
}
