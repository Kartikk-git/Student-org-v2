package com.kartik.studentorganizer

import com.kartik.studentorganizer.core.model.AppMode
import com.kartik.studentorganizer.core.model.OrganizationAccessPolicy
import com.kartik.studentorganizer.core.model.OrganizationAccount
import com.kartik.studentorganizer.core.model.OrganizationAccountStatus
import com.kartik.studentorganizer.core.model.OrganizationGate
import com.kartik.studentorganizer.core.model.OrganizationRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrganizationAccessPolicyTest {

    private fun account(
        role: OrganizationRole = OrganizationRole.STUDENT,
        active: Boolean = true,
        status: OrganizationAccountStatus = OrganizationAccountStatus.ACTIVE,
        name: String = "Ada Lovelace",
        email: String = "ada@example.edu",
    ) = OrganizationAccount(
        id = "00000000-0000-0000-0000-000000000001",
        role = role,
        active = active,
        status = status,
        name = name,
        email = email,
    )

    // ---- role / status parsing ------------------------------------------------

    @Test
    fun `role wire values parse case-insensitively and reject unknown roles`() {
        assertEquals(OrganizationRole.STUDENT, OrganizationRole.fromWire("student"))
        assertEquals(OrganizationRole.TEACHER, OrganizationRole.fromWire(" TEACHER "))
        assertEquals(OrganizationRole.ADMIN, OrganizationRole.fromWire("Admin"))
        assertNull(OrganizationRole.fromWire("PRINCIPAL"))
        assertNull(OrganizationRole.fromWire(null))
    }

    @Test
    fun `status wire values parse and reject unknown statuses`() {
        assertEquals(OrganizationAccountStatus.ACTIVE, OrganizationAccountStatus.fromWire("ACTIVE"))
        assertEquals(OrganizationAccountStatus.PENDING, OrganizationAccountStatus.fromWire("pending"))
        assertEquals(OrganizationAccountStatus.REJECTED, OrganizationAccountStatus.fromWire("REJECTED"))
        assertEquals(OrganizationAccountStatus.DISABLED, OrganizationAccountStatus.fromWire("DISABLED"))
        assertNull(OrganizationAccountStatus.fromWire("SUSPENDED"))
        assertNull(OrganizationAccountStatus.fromWire(""))
    }

    @Test
    fun `app mode only accepts its persisted values`() {
        assertEquals(AppMode.SELF, AppMode.fromStorage("SELF"))
        assertEquals(AppMode.ORGANIZATION, AppMode.fromStorage("ORGANIZATION"))
        assertNull(AppMode.fromStorage("UNDECIDED"))
        assertNull(AppMode.fromStorage(null))
    }

    @Test
    fun `portal names match the role labels shown on login screens`() {
        assertEquals("Student", OrganizationRole.STUDENT.portalName)
        assertEquals("Faculty", OrganizationRole.TEACHER.portalName)
        assertEquals("Administration", OrganizationRole.ADMIN.portalName)
    }

    // ---- gate evaluation ------------------------------------------------------

    @Test
    fun `missing account row is rejected regardless of portal`() {
        assertEquals(OrganizationGate.MissingAccount, OrganizationAccessPolicy.evaluate(null))
        assertEquals(
            OrganizationGate.MissingAccount,
            OrganizationAccessPolicy.evaluate(null, OrganizationRole.STUDENT),
        )
    }

    @Test
    fun `active account opens its own portal`() {
        val student = account(role = OrganizationRole.STUDENT)
        val gate = OrganizationAccessPolicy.evaluate(student, OrganizationRole.STUDENT)
        assertTrue(gate is OrganizationGate.Active)
        assertEquals(student, (gate as OrganizationGate.Active).account)
    }

    @Test
    fun `active account with no expected portal is routed by its server role`() {
        val teacher = account(role = OrganizationRole.TEACHER)
        val gate = OrganizationAccessPolicy.evaluate(teacher)
        assertTrue(gate is OrganizationGate.Active)
        assertEquals(OrganizationRole.TEACHER, (gate as OrganizationGate.Active).account.role)

        val admin = account(role = OrganizationRole.ADMIN)
        assertTrue(OrganizationAccessPolicy.evaluate(admin) is OrganizationGate.Active)
    }

    @Test
    fun `wrong portal is reported with the actual role even when the account is active`() {
        val teacher = account(role = OrganizationRole.TEACHER)
        val gate = OrganizationAccessPolicy.evaluate(teacher, OrganizationRole.STUDENT)
        assertEquals(OrganizationGate.WrongPortal(OrganizationRole.TEACHER), gate)
        assertTrue(OrganizationAccessPolicy.blockedMessage(gate).contains("Faculty"))
        assertTrue(OrganizationAccessPolicy.blockedMessage(gate).contains("portal"))
    }

    @Test
    fun `pending student waits for approval and stays out of other portals`() {
        val pending = account(
            role = OrganizationRole.STUDENT,
            active = false,
            status = OrganizationAccountStatus.PENDING,
        )
        assertTrue(OrganizationAccessPolicy.evaluate(pending) is OrganizationGate.PendingApproval)
        assertTrue(
            OrganizationAccessPolicy.evaluate(pending, OrganizationRole.STUDENT)
                is OrganizationGate.PendingApproval
        )
        // A pending student row cannot unlock a staff portal.
        assertEquals(
            OrganizationGate.WrongPortal(OrganizationRole.STUDENT),
            OrganizationAccessPolicy.evaluate(pending, OrganizationRole.TEACHER),
        )
    }

    @Test
    fun `pending staff account is treated as disabled not pending approval`() {
        val pendingTeacher = account(
            role = OrganizationRole.TEACHER,
            active = false,
            status = OrganizationAccountStatus.PENDING,
        )
        assertTrue(OrganizationAccessPolicy.evaluate(pendingTeacher) is OrganizationGate.Disabled)
    }

    @Test
    fun `rejected registration is blocked even before the active check`() {
        val rejected = account(
            role = OrganizationRole.STUDENT,
            active = false,
            status = OrganizationAccountStatus.REJECTED,
        )
        val gate = OrganizationAccessPolicy.evaluate(rejected)
        assertTrue(gate is OrganizationGate.Rejected)
        assertEquals(rejected, (gate as OrganizationGate.Rejected).account)
    }

    @Test
    fun `disabled status or inactive flag blocks an otherwise active account`() {
        val disabledStatus = account(
            role = OrganizationRole.TEACHER,
            active = true,
            status = OrganizationAccountStatus.DISABLED,
        )
        assertTrue(OrganizationAccessPolicy.evaluate(disabledStatus) is OrganizationGate.Disabled)

        val inactiveFlag = account(
            role = OrganizationRole.ADMIN,
            active = false,
            status = OrganizationAccountStatus.ACTIVE,
        )
        assertTrue(OrganizationAccessPolicy.evaluate(inactiveFlag) is OrganizationGate.Disabled)
    }

    @Test
    fun `disabled is not masked by pending approval for a student row`() {
        val disabledStudent = account(
            role = OrganizationRole.STUDENT,
            active = false,
            status = OrganizationAccountStatus.DISABLED,
        )
        assertTrue(OrganizationAccessPolicy.evaluate(disabledStudent) is OrganizationGate.Disabled)
    }

    @Test
    fun `active gate has no blocked message`() {
        val gate = OrganizationAccessPolicy.evaluate(account())
        assertTrue(gate is OrganizationGate.Active)
        assertEquals("", OrganizationAccessPolicy.blockedMessage(gate))
    }

    @Test
    fun `blocked messages explain each non-active gate`() {
        val pending = account(active = false, status = OrganizationAccountStatus.PENDING)
        val rejected = account(active = false, status = OrganizationAccountStatus.REJECTED)
        val disabled = account(active = false, status = OrganizationAccountStatus.DISABLED)

        assertTrue(
            OrganizationAccessPolicy.blockedMessage(OrganizationGate.MissingAccount)
                .contains("No ClassNest account record")
        )
        assertTrue(
            OrganizationAccessPolicy.blockedMessage(
                OrganizationGate.PendingApproval(pending)
            ).contains("administrator approval")
        )
        assertTrue(
            OrganizationAccessPolicy.blockedMessage(OrganizationGate.Rejected(rejected))
                .contains("not approved")
        )
        assertTrue(
            OrganizationAccessPolicy.blockedMessage(OrganizationGate.Disabled(disabled))
                .contains("inactive or disabled")
        )
        assertTrue(
            OrganizationAccessPolicy.blockedMessage(
                OrganizationGate.WrongPortal(OrganizationRole.ADMIN)
            ).contains("Administration portal")
        )
    }
}
