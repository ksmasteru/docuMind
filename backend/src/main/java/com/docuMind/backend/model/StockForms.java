package com.docuMind.backend.model;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// the bodies of the Magasin page (StockController)
public final class StockForms {
    private StockForms() {}

    // a part created or changed; initialQuantity: creation only (written as a receipt « Stock initial »)
    public record PartForm(
        @NotBlank(message = "La référence est obligatoire.")
        @Size(max = 64, message = "La référence fait au plus 64 caractères.")
        String reference,
        @NotBlank(message = "La désignation est obligatoire.")
        @Size(max = 255, message = "La désignation fait au plus 255 caractères.")
        String designation,
        @Size(max = 16, message = "L'unité fait au plus 16 caractères.")
        String unit,
        @Min(value = 0, message = "Le seuil minimum ne peut pas être négatif.")
        @Max(value = 1_000_000, message = "Le seuil minimum dépasse 1 000 000.")
        Integer minQuantity,
        @Size(max = 255) String location,
        @DecimalMin(value = "0.00", message = "Le prix ne peut pas être négatif.")
        @Digits(integer = 10, fraction = 2, message = "Le prix a au plus 10 chiffres et 2 décimales.")
        BigDecimal unitPrice,
        @Min(value = 0, message = "La quantité initiale ne peut pas être négative.")
        @Max(value = 1_000_000, message = "La quantité initiale dépasse 1 000 000.")
        Integer initialQuantity,
        Boolean active
    ) {}

    // parts received into the store
    public record Receipt(
        @Min(value = 1, message = "Une réception compte au moins 1 pièce.")
        @Max(value = 1_000_000, message = "Une réception dépasse 1 000 000.")
        int quantity,
        @Size(max = 1000) String comment
    ) {}

    // an inventory count: what is really on the shelf replaces the quantity
    public record Count(
        @Min(value = 0, message = "Le comptage ne peut pas être négatif.")
        @Max(value = 1_000_000, message = "Le comptage dépasse 1 000 000.")
        int counted,
        @NotBlank(message = "Dites pourquoi le stock est corrigé (inventaire, casse…).")
        @Size(max = 1000) String comment
    ) {}
}
