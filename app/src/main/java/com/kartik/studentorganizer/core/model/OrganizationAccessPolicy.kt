package com.kartik.studentorganizer.core.model

/**
 * Pure decision for what an authenticated account may see. The login portal
 * passes [expectedRole] so a teacher signing into the student portal is stopped
 * before any shell opens; session restore passes `null` and is routed by the
 * server-authoritative role instead.
 */
sealed interface OrganizationGate {
    data object MissingAccount : OrganizationGate
    data class Active(val account: OrganizationAccount) : OrganizationGate
    data class PendingApproval(val account: OrganizationAccount) : OrganizationGate
    data class WrongPortal(val actualRole: OrganizationRole) : OrganizationGate
    data class Rejected(val account: OrganizationAccount) : OrganizationGate
    data class Disabled(val account: OrganizationAccount) : OrganizationGate
}

object OrganizationAccessPolicy {

    fun evaluate(
        account: OrganizationAccount?,
        expectedRole: OrganizationRole? = null,
    ): OrganizationGate {
        if (account == null) return OrganizationGate.MissingAccount

        if (expectedRole != null && account.role != expectedRole) {
            return OrganizationGate.WrongPortal(account.role)
        }

        return when {
            account.status == OrganizationAccountStatus.PENDING &&
                account.role == OrganizationRole.STUDENT ->
                OrganizationGate.PendingApproval(account)

            account.status == OrganizationAccountStatus.REJECTED ->
                OrganizationGate.Rejected(account)

            account.status == OrganizationAccountStatus.DISABLED ||
                !account.active ->
                OrganizationGate.Disabled(account)

            account.status == OrganizationAccountStatus.ACTIVE ->
                OrganizationGate.Active(account)

            else -> OrganizationGate.Disabled(account)
        }
    }

    /** User-facing explanation for every non-active gate. */
    fun blockedMessage(gate: OrganizationGate): String = when (gate) {
        OrganizationGate.MissingAccount ->
            "No ClassNest account record was found for this sign-in. " +
                "If you are a student, create an account instead."

        is OrganizationGate.WrongPortal ->
            "This is a ${gate.actualRole.portalName} account — " +
                "open the ${gate.actualRole.portalName} portal."

        is OrganizationGate.Rejected ->
            "This registration was not approved. Contact the administration office " +
                "if you think this is a mistake."

        is OrganizationGate.Disabled ->
            "This account is inactive or disabled. Contact the administration office."

        is OrganizationGate.PendingApproval ->
            "Your registration is waiting for administrator approval."

        is OrganizationGate.Active -> ""
    }
}
