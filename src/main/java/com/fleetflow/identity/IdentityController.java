package com.fleetflow.identity;

import com.fleetflow.common.PageResponse;
import com.fleetflow.identity.IdentityDtos.AcceptInvitationRequest;
import com.fleetflow.identity.IdentityDtos.DeclineInvitationRequest;
import com.fleetflow.identity.IdentityDtos.InvitationCreated;
import com.fleetflow.identity.IdentityDtos.InvitationView;
import com.fleetflow.identity.IdentityDtos.InviteRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.IdentityDtos.MeResponse;
import com.fleetflow.identity.IdentityDtos.MembershipUpdate;
import com.fleetflow.identity.IdentityDtos.TenantResponse;
import com.fleetflow.identity.IdentityDtos.TenantUpdate;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class IdentityController {
    private final AuthService auth;
    private final TenantService tenantService;
    private final MembershipService membershipService;
    private final InvitationService invitationService;

    public IdentityController(AuthService auth, TenantService tenantService,
                              MembershipService membershipService, InvitationService invitationService) {
        this.auth = auth; this.tenantService = tenantService;
        this.membershipService = membershipService; this.invitationService = invitationService;
    }

    @GetMapping("/me")
    public MeResponse me() { return auth.me(CurrentUser.get()); }

    @GetMapping("/me/memberships")
    public List<MemberOf> myWorkspaces() { return auth.myWorkspaces(CurrentUser.get()); }

    @GetMapping("/tenant")
    @PreAuthorize("hasAuthority('membership:manage') or hasAuthority('tenant:update')")
    public TenantResponse tenant() { return tenantService.current(CurrentUser.require()); }

    @PutMapping("/tenant")
    @PreAuthorize("hasAuthority('tenant:update')")
    public TenantResponse updateTenant(@Valid @RequestBody TenantUpdate r) {
        return tenantService.update(CurrentUser.require(), r);
    }

    @GetMapping("/memberships")
    @PreAuthorize("hasAuthority('membership:manage')")
    public List<MemberView> memberships() { return membershipService.list(CurrentUser.require()); }

    @PatchMapping("/memberships/{id}")
    @PreAuthorize("hasAuthority('membership:manage')")
    public MemberView updateMembership(@PathVariable UUID id, @RequestBody MembershipUpdate r) {
        return membershipService.update(CurrentUser.require(), id, r);
    }

    @PostMapping("/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('membership:manage')")
    public InvitationCreated invite(@Valid @RequestBody InviteRequest r) {
        return invitationService.invite(CurrentUser.require(), r);
    }

    @GetMapping("/invitations")
    @PreAuthorize("hasAuthority('membership:manage')")
    public PageResponse<InvitationView> invitations(@RequestParam(defaultValue = "0") int page,
                                                    @RequestParam(defaultValue = "20") int size) {
        return invitationService.list(CurrentUser.require(), page, size);
    }

    @DeleteMapping("/invitations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('membership:manage')")
    public void revoke(@PathVariable UUID id) { invitationService.revoke(CurrentUser.require(), id); }

    /** Public: authorised by the one-time invitation token. */
    @PostMapping("/invitations/accept")
    public LoginResponse accept(@Valid @RequestBody AcceptInvitationRequest r) { return invitationService.accept(r); }

    /** Public: authorised by the one-time invitation token. */
    @PostMapping("/invitations/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@Valid @RequestBody DeclineInvitationRequest r) { invitationService.decline(r.token()); }
}
