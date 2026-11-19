package com.fleetflow.dispatch;

import com.fleetflow.common.PageResponse;
import com.fleetflow.dispatch.DispatchDtos.AssignRequest;
import com.fleetflow.dispatch.DispatchDtos.AssignmentResponse;
import com.fleetflow.dispatch.DispatchDtos.CancelAssignmentRequest;
import com.fleetflow.dispatch.DispatchDtos.EligibleResources;
import com.fleetflow.dispatch.DispatchDtos.MyAssignment;
import com.fleetflow.dispatch.DispatchDtos.ReassignRequest;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class DispatchController {
    private final DispatchService service;

    public DispatchController(DispatchService service) { this.service = service; }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('shipment:assign')")
    public AssignmentResponse assign(@Valid @RequestBody AssignRequest r) { return service.assign(CurrentUser.require(), r); }

    @GetMapping("/assignments")
    @PreAuthorize("hasAuthority('dispatch:read')")
    public PageResponse<AssignmentResponse> list(@RequestParam(required = false) AssignmentStatus status,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return service.list(CurrentUser.require(), status, page, size);
    }

    /** Declared before /assignments/{id} semantics: literal path wins over the template. */
    @GetMapping("/assignments/my")
    @PreAuthorize("hasAuthority('shipment:update_status')")
    public List<MyAssignment> mine() { return service.mine(CurrentUser.require()); }

    @GetMapping("/assignments/{id}")
    @PreAuthorize("hasAuthority('dispatch:read')")
    public AssignmentResponse get(@PathVariable UUID id) { return service.get(CurrentUser.require(), id); }

    @PostMapping("/assignments/{id}/cancel")
    @PreAuthorize("hasAuthority('shipment:assign')")
    public AssignmentResponse cancel(@PathVariable UUID id, @Valid @RequestBody CancelAssignmentRequest r) {
        return service.cancel(CurrentUser.require(), id, r.reason());
    }

    @PostMapping("/assignments/{id}/reassign")
    @PreAuthorize("hasAuthority('shipment:assign')")
    public AssignmentResponse reassign(@PathVariable UUID id, @Valid @RequestBody ReassignRequest r) {
        return service.reassign(CurrentUser.require(), id, r);
    }

    @PostMapping("/assignments/{id}/accept")
    @PreAuthorize("hasAuthority('shipment:update_status')")
    public AssignmentResponse accept(@PathVariable UUID id) { return service.accept(CurrentUser.require(), id); }

    @GetMapping("/dispatch/eligible")
    @PreAuthorize("hasAuthority('shipment:assign')")
    public EligibleResources eligible(@RequestParam UUID shipmentId, @RequestParam Instant start, @RequestParam Instant end) {
        return service.eligible(CurrentUser.require(), shipmentId, start, end);
    }
}
