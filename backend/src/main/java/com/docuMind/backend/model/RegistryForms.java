package com.docuMind.backend.model;

import java.time.LocalDate;

import com.docuMind.backend.model.enums.PumpType;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// the bodies of the client and pump pages (ClientController, PumpController): creating one, or
// changing it (every field replaced; blank = cleared)
public final class RegistryForms {
    private RegistryForms() {}

    public record ClientForm(
        @NotBlank(message = "Le numéro client est obligatoire.")
        @Size(max = 32, message = "Le numéro client fait au plus 32 caractères.")
        String number,
        @NotBlank(message = "Le nom du client est obligatoire.")
        @Size(max = 255, message = "Le nom fait au plus 255 caractères.")
        String name,
        @Size(max = 255) String contactName,
        @Size(max = 64) String phone,
        @Email(message = "L'e-mail du client n'est pas valide.") @Size(max = 255) String email,
        @Size(max = 2000) String address,
        @Size(max = 4000) String notes,
        // null: unchanged (creation: active)
        Boolean active
    ) {}

    public record PumpForm(
        // creation only: the equipment code ("PHB3-J-07"); ignored on a change
        @Size(max = 64, message = "Le code équipement fait au plus 64 caractères.")
        String id,
        PumpType model,
        @Size(max = 64) String serialNumber,
        @Size(max = 255) String site,
        String clientId,
        LocalDate installedOn,
        @Min(value = 0, message = "Les heures de marche ne peuvent pas être négatives.")
        @Max(value = 10_000_000, message = "Les heures de marche dépassent 10 000 000.")
        Integer runningHours,
        @Size(max = 4000) String notes
    ) {}
}
