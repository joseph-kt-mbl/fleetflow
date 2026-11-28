package com.fleetflow.billing;

public record CustomerContactExportData(
        String name,
        String jobTitle,
        String email,
        String phone,
        boolean primaryContact
) {}