package com.docuMind.backend.model.enums;

// where the parts an intervention holds are (StockReservation). All declared now, like UserRole
public enum ReservationStatus {
    RESERVED,   // held for the intervention since the client accepted the devis (step 11)
    ISSUED,     // taken out of the store at step 13
    RELEASED    // given back: the intervention was cancelled, or a newer devis replaced this one
}
