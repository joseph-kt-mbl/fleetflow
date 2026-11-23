package com.fleetflow.customer;

import com.fleetflow.customer.CustomerDetailsDtos.AddressRequest;
import com.fleetflow.customer.CustomerDetailsDtos.AddressResponse;
import com.fleetflow.customer.CustomerDetailsDtos.AddressUpdate;
import com.fleetflow.customer.CustomerDetailsDtos.ContactRequest;
import com.fleetflow.customer.CustomerDetailsDtos.ContactResponse;
import com.fleetflow.customer.CustomerDetailsDtos.ContactUpdate;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/customers/{customerId}")
public class CustomerDetailsController {
    private final CustomerContactService contacts;
    private final CustomerAddressService addresses;

    public CustomerDetailsController(CustomerContactService contacts, CustomerAddressService addresses) {
        this.contacts = contacts; this.addresses = addresses;
    }

    // ---------------- contacts (FR-CUS-02) ----------------
    @GetMapping("/contacts")
    @PreAuthorize("hasAuthority('customer:read')")
    public List<ContactResponse> contacts(@PathVariable UUID customerId) {
        return contacts.list(CurrentUser.require(), customerId);
    }

    @PostMapping("/contacts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('customer:update')")
    public ContactResponse createContact(@PathVariable UUID customerId, @Valid @RequestBody ContactRequest r) {
        return contacts.create(CurrentUser.require(), customerId, r);
    }

    @PatchMapping("/contacts/{contactId}")
    @PreAuthorize("hasAuthority('customer:update')")
    public ContactResponse updateContact(@PathVariable UUID customerId, @PathVariable UUID contactId,
                                         @Valid @RequestBody ContactUpdate r) {
        return contacts.update(CurrentUser.require(), customerId, contactId, r);
    }

    @DeleteMapping("/contacts/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('customer:update')")
    public void deleteContact(@PathVariable UUID customerId, @PathVariable UUID contactId) {
        contacts.delete(CurrentUser.require(), customerId, contactId);
    }

    // ---------------- saved addresses (FR-CUS-03) ----------------
    @GetMapping("/addresses")
    @PreAuthorize("hasAuthority('customer:read')")
    public List<AddressResponse> addresses(@PathVariable UUID customerId,
                                           @RequestParam(defaultValue = "false") boolean includeArchived) {
        return addresses.list(CurrentUser.require(), customerId, includeArchived);
    }

    @PostMapping("/addresses")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('customer:update')")
    public AddressResponse createAddress(@PathVariable UUID customerId, @Valid @RequestBody AddressRequest r) {
        return addresses.create(CurrentUser.require(), customerId, r);
    }

    @PatchMapping("/addresses/{addressId}")
    @PreAuthorize("hasAuthority('customer:update')")
    public AddressResponse updateAddress(@PathVariable UUID customerId, @PathVariable UUID addressId,
                                         @Valid @RequestBody AddressUpdate r) {
        return addresses.update(CurrentUser.require(), customerId, addressId, r);
    }

    /** Archives the address; shipments created from it keep their copy of the text. */
    @DeleteMapping("/addresses/{addressId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('customer:update')")
    public void archiveAddress(@PathVariable UUID customerId, @PathVariable UUID addressId) {
        addresses.archive(CurrentUser.require(), customerId, addressId);
    }
}
