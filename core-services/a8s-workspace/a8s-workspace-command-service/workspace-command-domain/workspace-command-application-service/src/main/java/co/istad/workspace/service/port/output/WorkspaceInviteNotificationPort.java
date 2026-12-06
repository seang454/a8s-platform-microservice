package co.istad.workspace.service.port.output;

/**
 * Outbound port (Hexagonal Architecture) for delivering workspace invitation emails.
 */
public interface WorkspaceInviteNotificationPort {

    /**
     * Best-effort email dispatch for a workspace team invitation.
     *
     * @return true if handed off to the notification provider successfully, false otherwise.
     */
    boolean sendInvitationEmail(
            String toEmail,
            String workspaceName,
            String invitedBy,
            String role,
            String inviteLink
    );
}
