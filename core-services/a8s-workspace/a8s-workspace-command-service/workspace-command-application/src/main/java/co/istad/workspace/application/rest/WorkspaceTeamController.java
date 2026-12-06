package co.istad.workspace.application.rest;

import co.istad.a8scommonsecurity.util.TenantSecurityUtils;
import co.istad.workspace.domain.aggregate.WorkspaceAggregate;
import co.istad.workspace.domain.enums.SubscriptionTier;
import co.istad.workspace.service.port.input.GetWorkspaceUseCase;
import co.istad.workspace.service.port.output.WorkspaceInviteNotificationPort;
import co.istad.workspace.service.port.output.WorkspaceTeamPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
@RequestMapping("/api/v1/workspaces")
@RequiredArgsConstructor
@Slf4j
public class WorkspaceTeamController {

    private final GetWorkspaceUseCase getWorkspaceUseCase;
    private final WorkspaceTeamPort workspaceTeamPort;
    private final WorkspaceInviteNotificationPort inviteNotificationPort;

    @Value("${a8s.frontend-base-url:https://app.seang.shop}")
    private String frontendBaseUrl;

    public record InviteMemberRequest(String email, String role) {}

    public record UpdateMemberRoleRequest(String role) {}

    /**
     * 1. Workspace Switcher: returns all workspaces where caller is OWNER or a team member.
     */
    @GetMapping("/me")
    public ResponseEntity<List<Map<String, Object>>> getMyWorkspaces(Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        Map<UUID, Map<String, Object>> resultById = new LinkedHashMap<>();

        // Owned workspaces
        for (WorkspaceAggregate ws : getWorkspaceUseCase.getWorkspacesByUserUuid(callerUserId)) {
            resultById.put(ws.getId(), toWorkspaceSwitcherItem(ws, "OWNER", true));
        }

        // Joined team workspaces
        for (WorkspaceTeamPort.WorkspaceMemberRecord membership : workspaceTeamPort.findMembershipsByUserUuid(callerUserId)) {
            if (!resultById.containsKey(membership.workspaceId())) {
                getWorkspaceUseCase.getWorkspaceById(membership.workspaceId())
                        .ifPresent(ws -> resultById.put(ws.getId(), toWorkspaceSwitcherItem(ws, membership.role(), false)));
            }
        }

        return ResponseEntity.ok(new ArrayList<>(resultById.values()));
    }

    /**
     * 2. List all members of a workspace (Owner + Team Members).
     */
    @GetMapping("/{workspaceId}/members")
    public ResponseEntity<?> listMembers(@PathVariable UUID workspaceId, Authentication authentication) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();

        String callerRole = resolveWorkspaceRole(ws, authentication);
        if (callerRole == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        List<Map<String, Object>> members = new ArrayList<>();
        // Always include workspace owner first
        Map<String, Object> ownerRow = new LinkedHashMap<>();
        ownerRow.put("id", ws.getUserUuid().toString());
        ownerRow.put("workspaceId", ws.getId().toString());
        ownerRow.put("userUuid", ws.getUserUuid().toString());
        ownerRow.put("username", ws.getName().replace(" Workspace", ""));
        ownerRow.put("email", "");
        ownerRow.put("role", "OWNER");
        ownerRow.put("joinedAt", ws.getCreatedAt() != null ? ws.getCreatedAt().toString() : null);
        members.add(ownerRow);

        for (WorkspaceTeamPort.WorkspaceMemberRecord m : workspaceTeamPort.findMembersByWorkspaceId(workspaceId)) {
            if (m.userUuid().equals(ws.getUserUuid())) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.id().toString());
            row.put("workspaceId", m.workspaceId().toString());
            row.put("userUuid", m.userUuid().toString());
            row.put("username", m.username());
            row.put("email", m.email());
            row.put("role", m.role());
            row.put("joinedAt", m.joinedAt() != null ? m.joinedAt().toString() : null);
            members.add(row);
        }

        int maxMembers = maxTeamMembersForTier(ws.getPlanTier());
        return ResponseEntity.ok(Map.of(
                "workspaceId", ws.getId().toString(),
                "callerRole", callerRole,
                "planTier", ws.getPlanTier() != null ? ws.getPlanTier().name() : "FREE",
                "maxTeamMembers", maxMembers,
                "members", members
        ));
    }

    /**
     * 3. Promote / Demote member role (OWNER only: DEVELOPER / VIEWER).
     */
    @PatchMapping("/{workspaceId}/members/{userUuid}")
    public ResponseEntity<?> updateMemberRole(
            @PathVariable UUID workspaceId,
            @PathVariable UUID userUuid,
            @RequestBody UpdateMemberRoleRequest request,
            Authentication authentication
    ) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();
        if (!isWorkspaceOwnerOrAdmin(ws, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Only workspace OWNER can update member roles."));
        }
        if (userUuid.equals(ws.getUserUuid())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Cannot change the primary OWNER role."));
        }
        String normalizedRole = normalizeInviteRole(request != null ? request.role() : null);
        if (normalizedRole == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "Role must be DEVELOPER or VIEWER."));
        }

        WorkspaceTeamPort.WorkspaceMemberRecord existing = workspaceTeamPort.findMember(workspaceId, userUuid).orElse(null);
        if (existing == null) {
            return ResponseEntity.notFound().build();
        }
        WorkspaceTeamPort.WorkspaceMemberRecord updated = workspaceTeamPort.saveMember(
                new WorkspaceTeamPort.WorkspaceMemberRecord(
                        existing.id(), existing.workspaceId(), existing.userUuid(),
                        existing.username(), existing.email(), normalizedRole, existing.joinedAt()
                )
        );
        log.info("AUDIT MEMBER_ROLE_UPDATED workspace={} targetUser={} newRole={} by={}",
                workspaceId, userUuid, normalizedRole, TenantSecurityUtils.resolveCallerUsername(authentication));
        return ResponseEntity.ok(updated);
    }

    /**
     * 4. Remove a member from workspace (OWNER only).
     */
    @DeleteMapping("/{workspaceId}/members/{userUuid}")
    public ResponseEntity<?> removeMember(
            @PathVariable UUID workspaceId,
            @PathVariable UUID userUuid,
            Authentication authentication
    ) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();
        if (!isWorkspaceOwnerOrAdmin(ws, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Only workspace OWNER can remove members."));
        }
        if (userUuid.equals(ws.getUserUuid())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Cannot remove the primary workspace OWNER."));
        }
        workspaceTeamPort.deleteMember(workspaceId, userUuid);
        log.info("AUDIT MEMBER_REMOVED workspace={} targetUser={} by={}",
                workspaceId, userUuid, TenantSecurityUtils.resolveCallerUsername(authentication));
        return ResponseEntity.noContent().build();
    }

    /**
     * 5. Leave a shared workspace (non-owner member).
     */
    @DeleteMapping("/{workspaceId}/members/me")
    public ResponseEntity<?> leaveWorkspace(@PathVariable UUID workspaceId, Authentication authentication) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (callerUserId.equals(ws.getUserUuid())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Workspace OWNER cannot leave their own workspace."));
        }
        workspaceTeamPort.deleteMember(workspaceId, callerUserId);
        log.info("AUDIT MEMBER_LEFT workspace={} user={}", workspaceId, callerUserId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 6. List workspace invitations (OWNER only).
     */
    @GetMapping("/{workspaceId}/invitations")
    public ResponseEntity<?> listInvitations(@PathVariable UUID workspaceId, Authentication authentication) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();
        if (!isWorkspaceOwnerOrAdmin(ws, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        String base = frontendBaseUrl.replaceAll("/+$", "");
        List<Map<String, Object>> invites = workspaceTeamPort.findInvitationsByWorkspaceId(workspaceId).stream()
                .map(inv -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", inv.id().toString());
                    m.put("workspaceId", inv.workspaceId().toString());
                    m.put("invitedEmail", inv.invitedEmail());
                    m.put("role", inv.role());
                    m.put("status", inv.status());
                    m.put("inviteUrl", base + "/invitations/accept?token=" + inv.token());
                    m.put("createdAt", inv.createdAt().toString());
                    m.put("expiresAt", inv.expiresAt().toString());
                    return m;
                })
                .toList();
        return ResponseEntity.ok(invites);
    }

    /**
     * 7. Invite a teammate (OWNER only, enforces plan teamMembers limit).
     */
    @PostMapping("/{workspaceId}/invitations")
    public ResponseEntity<?> createInvitation(
            @PathVariable UUID workspaceId,
            @RequestBody InviteMemberRequest request,
            Authentication authentication
    ) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();
        if (!isWorkspaceOwnerOrAdmin(ws, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Only workspace OWNER can invite members."));
        }
        if (request == null || request.email() == null || !request.email().contains("@")) {
            return ResponseEntity.badRequest().body(Map.of("message", "A valid email address is required."));
        }
        String role = normalizeInviteRole(request.role());
        if (role == null) role = "DEVELOPER";

        // Enforce plan teamMembers limit: (1 owner + active members + pending invites) < maxTeamMembers
        int maxMembers = maxTeamMembersForTier(ws.getPlanTier());
        if (maxMembers > 0) {
            long activeMembers = 1 + workspaceTeamPort.findMembersByWorkspaceId(workspaceId).stream()
                    .filter(m -> !m.userUuid().equals(ws.getUserUuid()))
                    .count();
            long pendingInvites = workspaceTeamPort.findInvitationsByWorkspaceId(workspaceId).stream()
                    .filter(i -> "PENDING".equalsIgnoreCase(i.status()) && i.expiresAt().isAfter(Instant.now()))
                    .count();
            if (activeMembers + pendingInvites >= maxMembers) {
                return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                        "message", "Team member limit reached for plan " + ws.getPlanTier()
                                + " (max " + maxMembers + "). Upgrade your plan to invite more teammates.",
                        "maxTeamMembers", maxMembers
                ));
            }
        }

        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        String token = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        Instant now = Instant.now();
        WorkspaceTeamPort.WorkspaceInvitationRecord saved = workspaceTeamPort.saveInvitation(
                new WorkspaceTeamPort.WorkspaceInvitationRecord(
                        UUID.randomUUID(),
                        workspaceId,
                        request.email().trim().toLowerCase(),
                        role,
                        token,
                        "PENDING",
                        callerUserId != null ? callerUserId : ws.getUserUuid(),
                        now,
                        now.plus(7, ChronoUnit.DAYS)
                )
        );

        String inviteUrl = frontendBaseUrl.replaceAll("/+$", "") + "/invitations/accept?token=" + saved.token();
        String inviterName = TenantSecurityUtils.resolveCallerUsername(authentication);
        boolean emailSent = inviteNotificationPort.sendInvitationEmail(
                saved.invitedEmail(),
                ws.getName(),
                inviterName,
                saved.role(),
                inviteUrl
        );
        log.info("AUDIT MEMBER_INVITED workspace={} email={} role={} by={} emailSent={}",
                workspaceId, saved.invitedEmail(), saved.role(), inviterName, emailSent);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("id", saved.id().toString());
        resp.put("workspaceId", saved.workspaceId().toString());
        resp.put("invitedEmail", saved.invitedEmail());
        resp.put("role", saved.role());
        resp.put("status", saved.status());
        resp.put("token", saved.token());
        resp.put("inviteUrl", inviteUrl);
        resp.put("emailSent", emailSent);
        resp.put("expiresAt", saved.expiresAt().toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    /**
     * 8. Revoke a pending invitation (OWNER only).
     */
    @DeleteMapping("/{workspaceId}/invitations/{inviteId}")
    public ResponseEntity<?> revokeInvitation(
            @PathVariable UUID workspaceId,
            @PathVariable UUID inviteId,
            Authentication authentication
    ) {
        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(workspaceId).orElse(null);
        if (ws == null) return ResponseEntity.notFound().build();
        if (!isWorkspaceOwnerOrAdmin(ws, authentication)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        WorkspaceTeamPort.WorkspaceInvitationRecord inv = workspaceTeamPort.findInvitationById(inviteId).orElse(null);
        if (inv == null || !inv.workspaceId().equals(workspaceId)) {
            return ResponseEntity.notFound().build();
        }
        workspaceTeamPort.saveInvitation(new WorkspaceTeamPort.WorkspaceInvitationRecord(
                inv.id(), inv.workspaceId(), inv.invitedEmail(), inv.role(), inv.token(),
                "REVOKED", inv.invitedByUuid(), inv.createdAt(), inv.expiresAt()
        ));
        return ResponseEntity.noContent().build();
    }

    /**
     * 9. Accept a workspace invitation and join the team.
     */
    @PostMapping("/invitations/{token}/accept")
    public ResponseEntity<?> acceptInvitation(@PathVariable String token, Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Please sign in to accept this invitation."));
        }
        WorkspaceTeamPort.WorkspaceInvitationRecord inv = workspaceTeamPort.findInvitationByToken(token).orElse(null);
        if (inv == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Invitation not found."));
        }
        if (!"PENDING".equalsIgnoreCase(inv.status())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Invitation is already " + inv.status() + "."));
        }
        if (inv.expiresAt().isBefore(Instant.now())) {
            return ResponseEntity.status(HttpStatus.GONE).body(Map.of("message", "Invitation has expired."));
        }

        String callerUsername = TenantSecurityUtils.resolveCallerUsername(authentication);
        String callerEmail = resolveCallerEmail(authentication);

        WorkspaceTeamPort.WorkspaceMemberRecord existing = workspaceTeamPort.findMember(inv.workspaceId(), callerUserId).orElse(null);
        if (existing == null) {
            workspaceTeamPort.saveMember(new WorkspaceTeamPort.WorkspaceMemberRecord(
                    UUID.randomUUID(),
                    inv.workspaceId(),
                    callerUserId,
                    callerUsername != null ? callerUsername : "member",
                    callerEmail != null ? callerEmail : inv.invitedEmail(),
                    inv.role(),
                    Instant.now()
            ));
        }

        workspaceTeamPort.saveInvitation(new WorkspaceTeamPort.WorkspaceInvitationRecord(
                inv.id(), inv.workspaceId(), inv.invitedEmail(), inv.role(), inv.token(),
                "ACCEPTED", inv.invitedByUuid(), inv.createdAt(), inv.expiresAt()
        ));

        log.info("AUDIT MEMBER_JOINED workspace={} user={} role={}", inv.workspaceId(), callerUserId, inv.role());

        WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(inv.workspaceId()).orElse(null);
        return ResponseEntity.ok(Map.of(
                "workspaceId", inv.workspaceId().toString(),
                "workspaceName", ws != null ? ws.getName() : "Team Workspace",
                "role", inv.role(),
                "message", "Successfully joined workspace!"
        ));
    }

    /**
     * 10. List all PENDING non-expired invitations addressed to the currently signed-in user's email.
     */
    @GetMapping("/invitations/mine")
    public ResponseEntity<List<Map<String, Object>>> getMyPendingInvitations(Authentication authentication) {
        String callerEmail = resolveCallerEmail(authentication);
        if (callerEmail == null || callerEmail.isBlank()) {
            return ResponseEntity.ok(List.of());
        }
        Instant now = Instant.now();
        String base = frontendBaseUrl.replaceAll("/+$", "");
        List<Map<String, Object>> pending = workspaceTeamPort.findInvitationsByEmail(callerEmail).stream()
                .filter(inv -> "PENDING".equalsIgnoreCase(inv.status()) && inv.expiresAt().isAfter(now))
                .map(inv -> {
                    WorkspaceAggregate ws = getWorkspaceUseCase.getWorkspaceById(inv.workspaceId()).orElse(null);
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", inv.id().toString());
                    m.put("workspaceId", inv.workspaceId().toString());
                    m.put("workspaceName", ws != null ? ws.getName() : "Team Workspace");
                    m.put("invitedEmail", inv.invitedEmail());
                    m.put("role", inv.role());
                    m.put("token", inv.token());
                    m.put("inviteUrl", base + "/invitations/accept?token=" + inv.token());
                    m.put("createdAt", inv.createdAt().toString());
                    m.put("expiresAt", inv.expiresAt().toString());
                    return m;
                })
                .toList();
        return ResponseEntity.ok(pending);
    }

    /**
     * 11. Decline a pending workspace invitation.
     */
    @PostMapping("/invitations/{token}/decline")
    public ResponseEntity<?> declineInvitation(@PathVariable String token, Authentication authentication) {
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        WorkspaceTeamPort.WorkspaceInvitationRecord inv = workspaceTeamPort.findInvitationByToken(token).orElse(null);
        if (inv == null) {
            return ResponseEntity.notFound().build();
        }
        if (!"PENDING".equalsIgnoreCase(inv.status())) {
            return ResponseEntity.noContent().build();
        }
        workspaceTeamPort.saveInvitation(new WorkspaceTeamPort.WorkspaceInvitationRecord(
                inv.id(), inv.workspaceId(), inv.invitedEmail(), inv.role(), inv.token(),
                "DECLINED", inv.invitedByUuid(), inv.createdAt(), inv.expiresAt()
        ));
        return ResponseEntity.noContent().build();
    }

    private String resolveWorkspaceRole(WorkspaceAggregate ws, Authentication authentication) {
        if (TenantSecurityUtils.isAdmin(authentication)) return "OWNER";
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        if (callerUserId == null) return null;
        if (callerUserId.equals(ws.getUserUuid())) return "OWNER";
        return workspaceTeamPort.findMember(ws.getId(), callerUserId)
                .map(WorkspaceTeamPort.WorkspaceMemberRecord::role)
                .orElse(null);
    }

    private boolean isWorkspaceOwnerOrAdmin(WorkspaceAggregate ws, Authentication authentication) {
        if (TenantSecurityUtils.isAdmin(authentication)) return true;
        UUID callerUserId = TenantSecurityUtils.resolveCallerUserId(authentication);
        return callerUserId != null && callerUserId.equals(ws.getUserUuid());
    }

    private String normalizeInviteRole(String role) {
        if (role == null) return null;
        String upper = role.trim().toUpperCase();
        if ("DEVELOPER".equals(upper) || "EDITOR".equals(upper)) return "DEVELOPER";
        if ("VIEWER".equals(upper)) return "VIEWER";
        return null;
    }

    private int maxTeamMembersForTier(SubscriptionTier tier) {
        if (tier == null) return 1;
        return switch (tier.name().toUpperCase()) {
            case "FREE" -> 1;
            case "EDUCATION" -> 3;
            case "PLUS" -> 5;
            case "PRO" -> 20;
            case "PREMIUM", "ENTERPRISE" -> -1;
            default -> 3;
        };
    }

    private String resolveCallerEmail(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getClaimAsString("email");
        }
        return null;
    }

    private Map<String, Object> toWorkspaceSwitcherItem(WorkspaceAggregate ws, String role, boolean isPersonal) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ws.getId().toString());
        m.put("name", ws.getName());
        m.put("namespace", ws.getNamespace());
        m.put("planTier", ws.getPlanTier() != null ? ws.getPlanTier().name() : "FREE");
        m.put("role", role);
        m.put("isPersonal", isPersonal);
        return m;
    }
}
