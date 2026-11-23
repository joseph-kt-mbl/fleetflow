package com.fleetflow.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** Contacts (FR-CUS-02) and saved addresses (FR-CUS-03) of a customer. */
public final class CustomerDetailsDtos {
    private CustomerDetailsDtos() {}

    /** primary: null means "primary only if this is the customer's first contact". */
    public record ContactRequest(@NotBlank @Size(max = 150) String name, @Size(max = 100) String jobTitle,
                                 @Email @Size(max = 254) String email, @Size(max = 40) String phone,
                                 Boolean primary) {}

    /** Partial update: null fields are left unchanged. */
    public record ContactUpdate(@Size(min = 1, max = 150) String name, @Size(max = 100) String jobTitle,
                                @Email @Size(max = 254) String email, @Size(max = 40) String phone,
                                Boolean primary) {}

    public record ContactResponse(UUID id, UUID customerId, String name, String jobTitle, String email,
                                  String phone, boolean primary, Instant createdAt) {
        public static ContactResponse from(CustomerContact c) {
            return new ContactResponse(c.getId(), c.getCustomerId(), c.getName(), c.getJobTitle(), c.getEmail(),
                    c.getPhone(), c.isPrimaryContact(), c.getCreatedAt());
        }
    }

    public record AddressRequest(@NotBlank @Size(max = 100) String label, @NotNull AddressPurpose purpose,
                                 @NotBlank @Size(max = 255) String address, @NotBlank @Size(max = 100) String city,
                                 @NotBlank @Size(max = 100) String country) {}

    public record AddressUpdate(@Size(min = 1, max = 100) String label, AddressPurpose purpose,
                                @Size(min = 1, max = 255) String address, @Size(min = 1, max = 100) String city,
                                @Size(min = 1, max = 100) String country) {}

    public record AddressResponse(UUID id, UUID customerId, String label, AddressPurpose purpose, String address,
                                  String city, String country, boolean active, Instant createdAt) {
        public static AddressResponse from(CustomerAddress a) {
            return new AddressResponse(a.getId(), a.getCustomerId(), a.getLabel(), a.getPurpose(), a.getAddress(),
                    a.getCity(), a.getCountry(), a.isActive(), a.getCreatedAt());
        }
    }
}
