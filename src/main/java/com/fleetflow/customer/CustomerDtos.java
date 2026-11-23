package com.fleetflow.customer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CustomerDtos {
    private CustomerDtos() {}

    public record CustomerRequest(@NotBlank @Size(max = 150) String name,
                                @NotBlank @Size(max = 150) String contactName,
                                @Size(max = 120) String jobTitle,
                                @Email @Size(max = 254) String email,
                                @Size(max = 40) String phone, UUID userId) {}

    public record CustomerUpdate(@Size(max = 150) String name,
                                  UUID userId) {}

    public record CustomerContactResponse(
        UUID id,
        String name,
        String email,
        String phone,
        String jobTitle,
        Boolean isPrimary
        ) {
            public static CustomerContactResponse from(CustomerContact contact) {
                return new CustomerContactResponse(
                        contact.getId(),
                        contact.getName(),
                        contact.getEmail(),
                        contact.getPhone(),
                        contact.getJobTitle(),
                        contact.isPrimaryContact()
                );
            }
        }
    
    public record CustomerResponse(
        UUID id,
        UUID userId,
        String name,
        CustomerStatus status,
        Instant createdAt,
        List<CustomerContactResponse> contacts
        ) {
            public static CustomerResponse from(
                    Customer c,
                    List<CustomerContact> contacts
            ) {
                return new CustomerResponse(
                        c.getId(),
                        c.getUserId(),
                        c.getName(),
                        c.getStatus(),
                        c.getCreatedAt(),
                        contacts.stream()
                                .map(CustomerContactResponse::from)
                                .toList()
                );
            }
        }
    
    public record CustomerWithoutContactsResponse(
        UUID id,
        UUID userId,
        String name,
        CustomerStatus status,
        Instant createdAt
    )
    {
        public static CustomerWithoutContactsResponse from(Customer c) {
            return new CustomerWithoutContactsResponse(
                    c.getId(),
                    c.getUserId(),
                    c.getName(),
                    c.getStatus(),
                    c.getCreatedAt()
            );
        }
    }
}
