package com.fleetflow.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class CustomerDtos {
    private CustomerDtos() {}

    public record CustomerRequest(@NotBlank @Size(max = 150) String name, @Size(max = 120) String contactName,
                                  @Email @Size(max = 254) String email, @Size(max = 40) String phone, UUID userId) {}

    public record CustomerUpdate(@Size(max = 150) String name, @Size(max = 120) String contactName,
                                 @Email @Size(max = 254) String email, @Size(max = 40) String phone, UUID userId) {}

    public record CustomerResponse(UUID id, UUID userId, String name, String contactName, String email, String phone,
                                   CustomerStatus status, Instant createdAt) {
        public static CustomerResponse from(Customer c) {
            return new CustomerResponse(c.getId(), c.getUserId(), c.getName(), c.getContactName(), c.getEmail(),
                    c.getPhone(), c.getStatus(), c.getCreatedAt());
        }
    }
}
