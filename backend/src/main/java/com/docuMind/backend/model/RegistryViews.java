package com.docuMind.backend.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.docuMind.backend.model.enums.InterventionStatus;
import com.docuMind.backend.model.enums.PumpType;

// what the client and pump pages read (RegistryService)
public final class RegistryViews {
    private RegistryViews() {}

    public record ClientView(String id, String number, String name, String contactName, String phone, String email,
                             String address, String notes, boolean active, Instant createdAt, Instant updatedAt)
    {
        public static ClientView of(Client c)
        {
            return new ClientView(c.getId(), c.getNumber(), c.getName(), c.getContactName(), c.getPhone(), c.getEmail(),
                    c.getAddress(), c.getNotes(), c.isActive(), c.getCreatedAt(), c.getUpdatedAt());
        }
    }

    // client: its number and name, null when the pump has none (or it was not found)
    public record PumpView(String id, PumpType model, String serialNumber, String site, String clientId,
                           String clientNumber, String clientName, LocalDate installedOn, Integer runningHours,
                           String notes, String createdBy, Instant createdAt, Instant updatedAt)
    {
        public static PumpView of(Pump p, Client client)
        {
            return new PumpView(p.getId(), p.getModel(), p.getSerialNumber(), p.getSite(), p.getClientId(),
                    client == null ? null : client.getNumber(), client == null ? null : client.getName(),
                    p.getInstalledOn(), p.getRunningHours(), p.getNotes(), p.getCreatedBy(), p.getCreatedAt(), p.getUpdatedAt());
        }
    }

    // one intervention of a client, for its page: where it is
    public record InterventionLine(String id, String number, String equipmentId, int stepNumber, String stepLabel,
                                   InterventionStatus status, boolean urgent, Instant createdAt, Instant closedAt)
    {
        public static InterventionLine of(Intervention i)
        {
            return new InterventionLine(i.getId(), InterventionDetails.number(i), i.getEquipmentId(),
                    i.getCurrentStep().number(), i.getCurrentStep().getLabel(), i.getStatus(), i.isUrgent(),
                    i.getCreatedAt(), i.getClosedAt());
        }
    }

    // a client's page: the client, its pumps, its workshop interventions (newest first)
    public record ClientDetails(ClientView client, List<PumpView> pumps, List<InterventionLine> interventions) {}
}
