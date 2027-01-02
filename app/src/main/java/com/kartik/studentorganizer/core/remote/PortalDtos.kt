package com.kartik.studentorganizer.core.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// ---------------------------------------------------------------------------
// People, accounts and academic structure
// ---------------------------------------------------------------------------

@Serializable
data class PortalUserDto(
    val id: String,
    val role: String = "",
    val active: Boolean = false,
    val status: String = "",
    val name: String = "",
    val email: String = "",
    @SerialName("roll_number") val rollNumber: String? = null,
    @SerialName("employee_id") val employeeId: String? = null,
    @SerialName("programme_id") val programmeId: String? = null,
    @SerialName("term_id") val termId: String? = null,
    @SerialName("active_device_id") val activeDeviceId: String? = null,
    @SerialName("last_login_at") val lastLoginAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class RegistrationRequestDto(
    @SerialName("user_id") val userId: String,
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    @SerialName("desired_programme_id") val desiredProgrammeId: String? = null,
    @SerialName("desired_term_id") val desiredTermId: String? = null,
    @SerialName("desired_roll_number") val desiredRollNumber: String? = null,
    val status: String = "PENDING",
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("decision_note") val decisionNote: String? = null,
    @SerialName("enquiry_id") val enquiryId: String? = null,
    @SerialName("enrollment_id") val enrollmentId: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class AdmissionEnquiryDto(
    val id: String,
    val name: String = "",
    val email: String? = null,
    val phone: String? = null,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("registration_user_id") val registrationUserId: String? = null,
    @SerialName("desired_programme_id") val desiredProgrammeId: String? = null,
    @SerialName("desired_term_id") val desiredTermId: String? = null,
    val source: String = "WALK_IN",
    val status: String = "OPEN",
    val notes: JsonElement = JsonArray(emptyList()),
    @SerialName("follow_up_at") val followUpAt: String? = null,
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("converted_user_id") val convertedUserId: String? = null,
)

@Serializable
data class StudentProfileDto(
    @SerialName("user_id") val userId: String,
    @SerialName("date_of_birth") val dateOfBirth: String? = null,
    val phone: String? = null,
    @SerialName("guardian_name") val guardianName: String? = null,
    @SerialName("guardian_phone") val guardianPhone: String? = null,
    val address: String? = null,
    @SerialName("admission_year") val admissionYear: Int? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class TeacherProfileDto(
    @SerialName("user_id") val userId: String,
    @SerialName("employee_id") val employeeId: String? = null,
    val designation: String? = null,
    @SerialName("branch_id") val branchId: String? = null,
    @SerialName("join_date") val joinDate: String? = null,
    val status: String = "ACTIVE",
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class StudentSearchDto(
    val id: String,
    val name: String = "",
    @SerialName("roll_number") val rollNumber: String? = null,
    val email: String = "",
)

@Serializable
data class AcademicYearDto(
    val id: String,
    val name: String = "",
    @SerialName("start_date") val startDate: String = "",
    @SerialName("end_date") val endDate: String = "",
    val status: String = "ARCHIVED",
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class ProgrammeDto(
    val id: String,
    val code: String = "",
    val name: String = "",
    @SerialName("duration_terms") val durationTerms: Int = 8,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class BranchDto(
    val id: String,
    @SerialName("programme_id") val programmeId: String = "",
    val code: String = "",
    val name: String = "",
    val active: Boolean = true,
)

@Serializable
data class TermDto(
    val id: String,
    @SerialName("programme_id") val programmeId: String = "",
    val kind: String = "SEMESTER",
    val number: Int = 1,
    val label: String = "",
    val active: Boolean = true,
)

@Serializable
data class SectionDto(
    val id: String,
    @SerialName("academic_year_id") val academicYearId: String = "",
    @SerialName("programme_id") val programmeId: String = "",
    @SerialName("branch_id") val branchId: String? = null,
    @SerialName("year_of_study") val yearOfStudy: Int? = null,
    @SerialName("class_level") val classLevel: Int? = null,
    val label: String = "",
    @SerialName("class_teacher_id") val classTeacherId: String? = null,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class SubjectDto(
    val id: String,
    val code: String = "",
    val name: String = "",
    @SerialName("programme_id") val programmeId: String = "",
    @SerialName("term_id") val termId: String = "",
    val required: Boolean = true,
    val credits: Double? = null,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class OfferingDto(
    val id: String,
    @SerialName("academic_year_id") val academicYearId: String = "",
    @SerialName("subject_id") val subjectId: String = "",
    @SerialName("subject_code") val subjectCode: String = "",
    @SerialName("subject_name") val subjectName: String = "",
    @SerialName("term_id") val termId: String = "",
    @SerialName("programme_id") val programmeId: String = "",
    @SerialName("branch_id") val branchId: String? = null,
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("year_of_study") val yearOfStudy: Int? = null,
    val status: String = "ACTIVE",
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class OfferingTeacherDto(
    @SerialName("offering_id") val offeringId: String,
    @SerialName("teacher_id") val teacherId: String,
)

@Serializable
data class TimetableSlotDto(
    val id: String,
    @SerialName("offering_id") val offeringId: String = "",
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("day_of_week") val dayOfWeek: Int = 1,
    @SerialName("start_time") val startTime: String = "",
    @SerialName("end_time") val endTime: String = "",
    val room: String? = null,
    @SerialName("effective_from") val effectiveFrom: String? = null,
    @SerialName("effective_to") val effectiveTo: String? = null,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class EnrollmentDto(
    val id: String,
    @SerialName("academic_year_id") val academicYearId: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("student_name") val studentName: String = "",
    @SerialName("roll_number") val rollNumber: String = "",
    @SerialName("programme_id") val programmeId: String = "",
    @SerialName("term_id") val termId: String = "",
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("branch_id") val branchId: String? = null,
    @SerialName("year_of_study") val yearOfStudy: Int? = null,
    val status: String = "ACTIVE",
    @SerialName("enrolled_at") val enrolledAt: String? = null,
)

@Serializable
data class StudentCourseEnrollmentDto(
    @SerialName("student_id") val studentId: String,
    @SerialName("subject_id") val subjectId: String,
    @SerialName("term_id") val termId: String = "",
    @SerialName("subject_code") val subjectCode: String = "",
    @SerialName("subject_name") val subjectName: String = "",
    @SerialName("programme_id") val programmeId: String = "",
    val source: String = "AUTO_REQUIRED",
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class InstitutionConfigDto(
    val id: Int = 1,
    val name: String = "ClassNest Institution",
    val timezone: String = "Asia/Kolkata",
    val currency: String = "INR",
    @SerialName("structure_type") val structureType: String = "SEMESTER",
    @SerialName("term_label") val termLabel: String = "Semester",
    @SerialName("qr_rotation_sec") val qrRotationSec: Int = 15,
    @SerialName("qr_ttl_sec") val qrTtlSec: Int = 45,
    @SerialName("session_grace_min") val sessionGraceMin: Int = 10,
    @SerialName("allow_adhoc_sessions") val allowAdhocSessions: Boolean = false,
    @SerialName("attendance_threshold_pct") val attendanceThresholdPct: Int = 75,
    @SerialName("updated_at") val updatedAt: String? = null,
)

// ---------------------------------------------------------------------------
// Notes and sharing
// ---------------------------------------------------------------------------

@Serializable
data class NoteDto(
    val id: String,
    @SerialName("owner_id") val ownerId: String = "",
    val kind: String = "STUDENT_PRIVATE",
    val title: String = "",
    val body: String = "",
    val attachments: JsonElement = JsonArray(emptyList()),
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("offering_id") val offeringId: String? = null,
    @SerialName("section_id") val sectionId: String? = null,
    val audience: String = "PRIVATE",
    @SerialName("published_at") val publishedAt: String? = null,
    val revision: Int = 1,
    val status: String = "ACTIVE",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    // Joined / computed fields returned by list ops.
    @SerialName("owner_name") val ownerName: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("subject_code") val subjectCode: String? = null,
    @SerialName("section_label") val sectionLabel: String? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("delivered_at") val deliveredAt: String? = null,
)

@Serializable
data class NoteShareRequestDto(
    val id: String,
    @SerialName("from_user_id") val fromUserId: String = "",
    @SerialName("to_user_id") val toUserId: String = "",
    @SerialName("note_id") val noteId: String? = null,
    val title: String = "",
    val message: String? = null,
    val status: String = "PENDING",
    @SerialName("snapshot_body") val snapshotBody: String? = null,
    @SerialName("snapshot_attachments") val snapshotAttachments: JsonElement = JsonArray(emptyList()),
    // `list_share_requests` only sends the body/attachments once ACCEPTED for
    // incoming requests; outgoing requests can preview what was sent.
    @SerialName("preview_body") val previewBody: String? = null,
    @SerialName("preview_attachments") val previewAttachments: JsonElement = JsonArray(emptyList()),
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("decided_at") val decidedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("accepted_note_id") val acceptedNoteId: String? = null,
    // Joined names from the list ops.
    @SerialName("from_name") val fromName: String? = null,
    @SerialName("to_name") val toName: String? = null,
    @SerialName("from_roll_number") val fromRollNumber: String? = null,
)

@Serializable
data class NoteDeliveryDto(
    @SerialName("note_id") val noteId: String,
    @SerialName("student_id") val studentId: String,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("offering_id") val offeringId: String? = null,
    val status: String = "AUTO_ACCEPTED",
    @SerialName("delivered_at") val deliveredAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
)

// ---------------------------------------------------------------------------
// Self-study
// ---------------------------------------------------------------------------

@Serializable
data class StudySessionDto(
    val id: String,
    @SerialName("student_id") val studentId: String = "",
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("start_at") val startAt: String = "",
    @SerialName("end_at") val endAt: String = "",
    @SerialName("duration_sec") val durationSec: Int = 0,
    val source: String = "TIMER",
    val note: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("request_key") val requestKey: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
)

@Serializable
data class ActiveStudySessionDto(
    @SerialName("student_id") val studentId: String = "",
    @SerialName("started_at") val startedAt: String = "",
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("goal_minutes") val goalMinutes: Int? = null,
    @SerialName("focus_mode") val focusMode: Boolean = false,
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

// ---------------------------------------------------------------------------
// Attendance
// ---------------------------------------------------------------------------

@Serializable
data class AttendanceSessionDto(
    val id: String,
    @SerialName("offering_id") val offeringId: String = "",
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_code") val subjectCode: String = "",
    @SerialName("subject_name") val subjectName: String = "",
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("branch_id") val branchId: String? = null,
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("teacher_name") val teacherName: String = "",
    @SerialName("slot_id") val slotId: String? = null,
    val date: String = "",
    @SerialName("scheduled_start_at") val scheduledStartAt: String? = null,
    @SerialName("scheduled_end_at") val scheduledEndAt: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    val status: String = "OPEN",
    val origin: String = "TEACHER_QR",
    val adhoc: Boolean = false,
    @SerialName("teacher_session_missing") val teacherSessionMissing: Boolean = false,
    @SerialName("qr_rotation_sec") val qrRotationSec: Int = 15,
    val counts: JsonElement = JsonNull,
    @SerialName("offline_batch_id") val offlineBatchId: String? = null,
    @SerialName("finalized_at") val finalizedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    val countPresent: Int get() = count("present")
    val countAbsent: Int get() = count("absent")
    val countManual: Int get() = count("manual")
    val countOffline: Int get() = count("offline")
    val countFinalized: Int get() = count("finalized")

    private fun count(key: String): Int =
        ((counts as? JsonObject)?.get(key) as? JsonPrimitive)?.content?.toIntOrNull() ?: 0
}

@Serializable
data class AttendanceRecordDto(
    val id: String,
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("offering_id") val offeringId: String = "",
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("student_name") val studentName: String = "",
    @SerialName("roll_number") val rollNumber: String = "",
    val date: String = "",
    @SerialName("teacher_status") val teacherStatus: String? = null,
    @SerialName("teacher_source") val teacherSource: String? = null,
    @SerialName("marked_at") val markedAt: String? = null,
    @SerialName("marked_by") val markedBy: String? = null,
    @SerialName("manual_reason") val manualReason: String? = null,
    @SerialName("offline_status") val offlineStatus: String? = null,
    @SerialName("offline_batch_id") val offlineBatchId: String? = null,
    @SerialName("verification_status") val verificationStatus: String = "PENDING",
    @SerialName("conflict_type") val conflictType: String? = null,
    val finalized: Boolean = false,
    @SerialName("final_status") val finalStatus: String? = null,
    @SerialName("finalized_at") val finalizedAt: String? = null,
    @SerialName("resolved_by") val resolvedBy: String? = null,
    @SerialName("resolution_reason") val resolutionReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class ReconciliationCaseDto(
    val id: String,
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("offering_id") val offeringId: String = "",
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("student_name") val studentName: String = "",
    @SerialName("roll_number") val rollNumber: String = "",
    val date: String = "",
    @SerialName("teacher_status") val teacherStatus: String? = null,
    @SerialName("offline_status") val offlineStatus: String? = null,
    @SerialName("conflict_type") val conflictType: String = "",
    val status: String = "OPEN",
    val resolution: String? = null,
    @SerialName("resolution_note") val resolutionNote: String? = null,
    @SerialName("resolved_by") val resolvedBy: String? = null,
    @SerialName("resolved_at") val resolvedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class AttendanceCorrectionDto(
    val id: Long = 0,
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("before_status") val beforeStatus: String = "",
    @SerialName("after_status") val afterStatus: String = "",
    val reason: String = "",
    @SerialName("corrected_by") val correctedBy: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class AttendanceSummaryDto(
    @SerialName("student_id") val studentId: String = "",
    @SerialName("offering_id") val offeringId: String = "",
    @SerialName("section_id") val sectionId: String = "",
    @SerialName("academic_year_id") val academicYearId: String = "",
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("finalized_sessions") val finalizedSessions: Int = 0,
    val present: Int = 0,
    val absent: Int = 0,
    val late: Int = 0,
    val excused: Int = 0,
    @SerialName("percentage_bps") val percentageBps: Int = 0,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("subject_code") val subjectCode: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("roll_number") val rollNumber: String? = null,
)

@Serializable
data class HolidayDto(
    val id: String,
    @SerialName("academic_year_id") val academicYearId: String = "",
    val date: String = "",
    val name: String = "",
    @SerialName("created_at") val createdAt: String? = null,
)

// ---------------------------------------------------------------------------
// Staff: shifts, punches, leave, regularisation
// ---------------------------------------------------------------------------

@Serializable
data class StaffShiftDto(
    val id: String,
    val name: String = "",
    @SerialName("start_time") val startTime: String = "",
    @SerialName("end_time") val endTime: String = "",
    @SerialName("late_grace_min") val lateGraceMin: Int = 10,
    @SerialName("half_day_min_minutes") val halfDayMinMinutes: Int = 240,
    @SerialName("working_days") val workingDays: JsonElement = JsonArray(emptyList()),
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class StaffPunchEventDto(
    val id: String,
    @SerialName("teacher_id") val teacherId: String = "",
    val type: String = "",
    @SerialName("punched_at") val punchedAt: String = "",
    val date: String = "",
    @SerialName("device_id") val deviceId: String? = null,
    @SerialName("request_id") val requestId: String = "",
    val source: String = "ANDROID",
)

@Serializable
data class LeaveTypeDto(
    val id: String,
    val code: String = "",
    val name: String = "",
    val paid: Boolean = true,
    @SerialName("requires_document") val requiresDocument: Boolean = false,
    @SerialName("half_day_allowed") val halfDayAllowed: Boolean = true,
    @SerialName("annual_entitlement_days") val annualEntitlementDays: Double = 0.0,
    @SerialName("display_order") val displayOrder: Int = 0,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class LeaveRequestDto(
    val id: String,
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("teacher_name") val teacherName: String = "",
    @SerialName("type_id") val typeId: String = "",
    @SerialName("type_code") val typeCode: String = "",
    @SerialName("from_date") val fromDate: String = "",
    @SerialName("to_date") val toDate: String = "",
    @SerialName("half_day") val halfDay: String = "NONE",
    @SerialName("working_days") val workingDays: Double = 0.0,
    val reason: String = "",
    @SerialName("attachment_path") val attachmentPath: String? = null,
    @SerialName("attachment_name") val attachmentName: String? = null,
    @SerialName("attachment_content_type") val attachmentContentType: String? = null,
    @SerialName("attachment_size") val attachmentSize: Long? = null,
    val status: String = "PENDING",
    @SerialName("approver_id") val approverId: String? = null,
    @SerialName("decided_at") val decidedAt: String? = null,
    @SerialName("decision_note") val decisionNote: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class LeaveBalanceDto(
    @SerialName("teacher_id") val teacherId: String = "",
    val year: Int = 0,
    @SerialName("type_id") val typeId: String = "",
    val entitled: Double = 0.0,
    val used: Double = 0.0,
    val pending: Double = 0.0,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("type_code") val typeCode: String? = null,
    @SerialName("type_name") val typeName: String? = null,
)

@Serializable
data class StaffDailyAttendanceDto(
    @SerialName("teacher_id") val teacherId: String = "",
    val date: String = "",
    @SerialName("shift_id") val shiftId: String? = null,
    @SerialName("first_in_at") val firstInAt: String? = null,
    @SerialName("last_out_at") val lastOutAt: String? = null,
    @SerialName("worked_minutes") val workedMinutes: Int = 0,
    @SerialName("late_minutes") val lateMinutes: Int = 0,
    @SerialName("early_leave_minutes") val earlyLeaveMinutes: Int = 0,
    val status: String = "ABSENT",
    @SerialName("leave_request_id") val leaveRequestId: String? = null,
    @SerialName("regularization_request_id") val regularizationRequestId: String? = null,
    @SerialName("computed_at") val computedAt: String? = null,
    @SerialName("teacher_name") val teacherName: String? = null,
)

@Serializable
data class StaffRegularizationRequestDto(
    val id: String,
    @SerialName("teacher_id") val teacherId: String = "",
    @SerialName("teacher_name") val teacherName: String = "",
    val date: String = "",
    @SerialName("requested_in_at") val requestedInAt: String? = null,
    @SerialName("requested_out_at") val requestedOutAt: String? = null,
    val reason: String = "",
    val status: String = "PENDING",
    @SerialName("decided_by") val decidedBy: String? = null,
    @SerialName("decided_at") val decidedAt: String? = null,
    @SerialName("decision_note") val decisionNote: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

// ---------------------------------------------------------------------------
// Fees
// ---------------------------------------------------------------------------

@Serializable
data class FeeHeadDto(
    val id: String,
    val code: String = "",
    val name: String = "",
    val category: String = "TUITION",
    val refundable: Boolean = false,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class ConcessionDto(
    val id: String,
    val code: String = "",
    val name: String = "",
    val category: String = "OTHER",
    @SerialName("default_amount_paise") val defaultAmountPaise: Long? = null,
    @SerialName("default_percent_bps") val defaultPercentBps: Int? = null,
    val active: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class FeeStructureDto(
    val id: String,
    @SerialName("academic_year_id") val academicYearId: String = "",
    val name: String = "",
    @SerialName("programme_id") val programmeId: String? = null,
    @SerialName("branch_id") val branchId: String? = null,
    @SerialName("term_id") val termId: String? = null,
    @SerialName("year_of_study") val yearOfStudy: Int? = null,
    val items: JsonElement = JsonArray(emptyList()),
    @SerialName("total_paise") val totalPaise: Long = 0,
    @SerialName("payment_link_url") val paymentLinkUrl: String? = null,
    @SerialName("payment_link_label") val paymentLinkLabel: String? = null,
    val instructions: String? = null,
    val version: Int = 1,
    @SerialName("root_structure_id") val rootStructureId: String? = null,
    val status: String = "DRAFT",
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class FeeInvoiceDto(
    val id: String,
    @SerialName("invoice_no") val invoiceNo: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("student_name") val studentName: String = "",
    @SerialName("roll_number") val rollNumber: String = "",
    @SerialName("academic_year_id") val academicYearId: String = "",
    @SerialName("section_id") val sectionId: String? = null,
    @SerialName("structure_id") val structureId: String? = null,
    @SerialName("structure_version") val structureVersion: Int = 1,
    val title: String = "",
    @SerialName("line_items") val lineItems: JsonElement = JsonArray(emptyList()),
    val concessions: JsonElement = JsonArray(emptyList()),
    @SerialName("total_paise") val totalPaise: Long = 0,
    @SerialName("conceded_paise") val concededPaise: Long = 0,
    @SerialName("paid_paise") val paidPaise: Long = 0,
    @SerialName("balance_paise") val balancePaise: Long = 0,
    @SerialName("due_date") val dueDate: String? = null,
    @SerialName("payment_link_url") val paymentLinkUrl: String? = null,
    @SerialName("payment_link_label") val paymentLinkLabel: String? = null,
    val instructions: String? = null,
    val status: String = "UNPAID",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class FeePaymentDto(
    val id: String,
    @SerialName("receipt_no") val receiptNo: String = "",
    @SerialName("invoice_id") val invoiceId: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("student_name") val studentName: String = "",
    @SerialName("amount_paise") val amountPaise: Long = 0,
    val method: String = "CASH",
    val mode: String = "OFFLINE_COLLECTION",
    @SerialName("reference_no") val referenceNo: String? = null,
    @SerialName("verified_by") val verifiedBy: String? = null,
    val status: String = "SUCCESS",
    @SerialName("paid_at") val paidAt: String? = null,
    @SerialName("recorded_by") val recordedBy: String? = null,
    @SerialName("idempotency_key") val idempotencyKey: String = "",
    val note: String? = null,
    @SerialName("receipt_snapshot") val receiptSnapshot: JsonElement = JsonObject(emptyMap()),
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class FeeAdjustmentDto(
    val id: String,
    @SerialName("invoice_id") val invoiceId: String = "",
    @SerialName("student_id") val studentId: String = "",
    val kind: String = "",
    @SerialName("concession_id") val concessionId: String? = null,
    @SerialName("amount_paise") val amountPaise: Long = 0,
    val reason: String = "",
    @SerialName("approved_by") val approvedBy: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

@Serializable
data class PaymentReferenceDto(
    val id: String,
    @SerialName("invoice_id") val invoiceId: String = "",
    @SerialName("student_id") val studentId: String = "",
    @SerialName("amount_paise") val amountPaise: Long = 0,
    @SerialName("reference_no") val referenceNo: String = "",
    val note: String? = null,
    val status: String = "SUBMITTED",
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("student_name") val studentName: String? = null,
    @SerialName("invoice_no") val invoiceNo: String? = null,
)

// ---------------------------------------------------------------------------
// Communications: announcements, polls, notifications
// ---------------------------------------------------------------------------

@Serializable
data class AnnouncementDto(
    val id: String,
    val title: String = "",
    val body: String = "",
    val attachments: JsonElement = JsonArray(emptyList()),
    val audience: JsonElement = JsonObject(emptyMap()),
    @SerialName("audience_summary") val audienceSummary: String = "",
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("created_by_name") val createdByName: String = "",
    @SerialName("created_by_role") val createdByRole: String = "ADMIN",
    @SerialName("published_at") val publishedAt: String? = null,
    val pinned: Boolean = false,
    @SerialName("expires_at") val expiresAt: String? = null,
    val status: String = "PUBLISHED",
    @SerialName("recipient_count") val recipientCount: Int = 0,
    @SerialName("read_count") val readCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("is_mine") val isMine: Boolean = false,
    @SerialName("read_at") val readAt: String? = null,
)

@Serializable
data class PollOptionDto(
    val id: String = "",
    val text: String = "",
)

@Serializable
data class PollDto(
    val id: String,
    val question: String = "",
    val description: String? = null,
    val options: JsonElement = JsonArray(emptyList()),
    @SerialName("allow_multiple") val allowMultiple: Boolean = false,
    val audience: JsonElement = JsonObject(emptyMap()),
    @SerialName("audience_summary") val audienceSummary: String = "",
    val anonymous: Boolean = true,
    @SerialName("opens_at") val opensAt: String? = null,
    @SerialName("closes_at") val closesAt: String? = null,
    val status: String = "OPEN",
    @SerialName("option_counts") val optionCounts: JsonElement = JsonObject(emptyMap()),
    @SerialName("total_responses") val totalResponses: Int = 0,
    @SerialName("created_by") val createdBy: String? = null,
    @SerialName("created_by_name") val createdByName: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("effective_status") val effectiveStatus: String? = null,
    @SerialName("my_selection") val mySelection: JsonElement = JsonArray(emptyList()),
    @SerialName("responded_at") val respondedAt: String? = null,
    @SerialName("has_responded") val hasResponded: Boolean = false,
) {
    /** `list_polls` reports the effective status separately for creators. */
    val liveStatus: String get() = effectiveStatus ?: status

    /** Option ids this user picked, read from `my_selection`. */
    val selectedOptionIds: List<String>
        get() = (mySelection as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            .orEmpty()
}

@Serializable
data class PollResultOptionDto(
    val id: String = "",
    val text: String = "",
    val count: Int = 0,
)

@Serializable
data class PollResponseRowDto(
    @SerialName("user_id") val userId: String? = null,
    val name: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    @SerialName("selected_option_ids") val selectedOptionIds: JsonElement = JsonArray(emptyList()),
)

@Serializable
data class StudentAttendanceRecentDto(
    val id: String = "",
    val date: String = "",
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("subject_code") val subjectCode: String = "",
    @SerialName("subject_name") val subjectName: String = "",
    @SerialName("teacher_status") val teacherStatus: String? = null,
    @SerialName("teacher_source") val teacherSource: String? = null,
    @SerialName("offline_status") val offlineStatus: String? = null,
    @SerialName("verification_status") val verificationStatus: String = "",
    val finalized: Boolean = false,
    @SerialName("final_status") val finalStatus: String? = null,
    @SerialName("marked_at") val markedAt: String? = null,
    @SerialName("finalized_at") val finalizedAt: String? = null,
    @SerialName("manual_reason") val manualReason: String? = null,
) {
    /** What the student should actually see: final when published, else the provisional mark. */
    val displayStatus: String? get() = if (finalized) finalStatus else (teacherStatus ?: offlineStatus)
}

@Serializable
data class SessionRosterRowDto(
    @SerialName("student_id") val studentId: String = "",
    @SerialName("student_name") val studentName: String = "",
    @SerialName("roll_number") val rollNumber: String = "",
    @SerialName("record_id") val recordId: String? = null,
    @SerialName("teacher_status") val teacherStatus: String? = null,
    @SerialName("teacher_source") val teacherSource: String? = null,
    @SerialName("manual_reason") val manualReason: String? = null,
    @SerialName("offline_status") val offlineStatus: String? = null,
    @SerialName("verification_status") val verificationStatus: String? = null,
    @SerialName("conflict_type") val conflictType: String? = null,
    val finalized: Boolean = false,
    @SerialName("final_status") val finalStatus: String? = null,
    @SerialName("marked_at") val markedAt: String? = null,
    @SerialName("finalized_at") val finalizedAt: String? = null,
    @SerialName("resolution_reason") val resolutionReason: String? = null,
)

@Serializable
data class OfflineAttendanceBatchDto(
    val id: String = "",
    @SerialName("session_id") val sessionId: String = "",
    @SerialName("offering_id") val offeringId: String = "",
    val date: String = "",
    val source: String = "PHYSICAL_ROLLCALL",
    val version: Int = 1,
    val reason: String? = null,
    val status: String = "APPLIED",
    @SerialName("entered_by") val enteredBy: String? = null,
    @SerialName("entered_at") val enteredAt: String? = null,
    @SerialName("supersedes_batch_id") val supersedesBatchId: String? = null,
) {
    // `to_jsonb(batch)` uses the table column name `sheet_path`.
    @SerialName("sheet_path") val sheetPath: String? = null
}

@Serializable
data class FeeSummaryDto(
    val invoices: Int = 0,
    val unpaid: Int = 0,
    val partial: Int = 0,
    val paid: Int = 0,
    @SerialName("invoiced_paise") val invoicedPaise: Long = 0,
    @SerialName("conceded_paise") val concededPaise: Long = 0,
    @SerialName("collected_paise") val collectedPaise: Long = 0,
    @SerialName("outstanding_paise") val outstandingPaise: Long = 0,
)

@Serializable
data class StaffOverviewRowDto(
    val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "",
    @SerialName("employee_id") val employeeId: String? = null,
    val active: Boolean = false,
    val status: String = "",
    @SerialName("today_status") val todayStatus: String? = null,
    @SerialName("first_in_at") val firstInAt: String? = null,
    @SerialName("last_out_at") val lastOutAt: String? = null,
    @SerialName("worked_minutes") val workedMinutes: Int? = null,
    @SerialName("late_minutes") val lateMinutes: Int? = null,
)

@Serializable
data class LeaveBalanceOverviewDto(
    @SerialName("type_id") val typeId: String = "",
    val year: Int = 0,
    val entitled: Double = 0.0,
    val used: Double = 0.0,
    val pending: Double = 0.0,
    val code: String = "",
    val name: String = "",
    val paid: Boolean = true,
    @SerialName("requires_document") val requiresDocument: Boolean = false,
    @SerialName("half_day_allowed") val halfDayAllowed: Boolean = true,
    @SerialName("annual_entitlement_days") val annualEntitlementDays: Double = 0.0,
    @SerialName("display_order") val displayOrder: Int = 0,
)

@Serializable
data class NotificationDto(
    val id: String,
    @SerialName("user_id") val userId: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    @SerialName("ref_type") val refType: String? = null,
    @SerialName("ref_id") val refId: String? = null,
    @SerialName("action_required") val actionRequired: Boolean = false,
    @SerialName("action_completed_at") val actionCompletedAt: String? = null,
    @SerialName("read_at") val readAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

// ---------------------------------------------------------------------------
// RPC response envelopes. Each carries `ok` plus one or more payload fields.
// ---------------------------------------------------------------------------

@Serializable
data class PortalOkDto(val ok: Boolean = true)

@Serializable
data class RegistrationApprovalDto(
    val ok: Boolean = true,
    val userId: String = "",
    val status: String = "",
    val active: Boolean = false,
    val rollNumber: String? = null,
    val coursesAdded: Int = 0,
)

@Serializable
data class AttendanceMarkResultDto(
    val ok: Boolean = false,
    val error: String? = null,
    val status: String? = null,
    @SerialName("marked_at") val markedAt: String? = null,
    @SerialName("subject_code") val subjectCode: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("already_marked") val alreadyMarked: Boolean = false,
)

@Serializable
data class QrTokenDto(
    val token: String = "",
    val payload: String = "",
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("rotation_sec") val rotationSec: Int = 15,
    // The RPC returns `version`; the attendance session separately exposes
    // `qr_rotation_sec`. Both are accepted so the QR countdown is honest.
    val version: Int = 1,
    @SerialName("server_now") val serverNow: String? = null,
) {
    val rotationSeconds: Int get() = if (rotationSec in 5..120) rotationSec else 15
}

/** Result of `attendance.start_session` (built in the repository). */
data class AttendanceStartResult(
    val session: AttendanceSessionDto,
    val qr: QrTokenDto?,
    val alreadyOpen: Boolean,
    val serverNow: String?,
)

data class StudentAttendanceOverview(
    val thresholdPct: Int = 75,
    val pendingCount: Int = 0,
    val summaries: List<AttendanceSummaryDto> = emptyList(),
    val recent: List<StudentAttendanceRecentDto> = emptyList(),
)

data class SessionDetail(
    val session: AttendanceSessionDto? = null,
    val roster: List<SessionRosterRowDto> = emptyList(),
    val openCases: List<ReconciliationCaseDto> = emptyList(),
    val batches: List<OfflineAttendanceBatchDto> = emptyList(),
)

data class AttendanceReportResult(
    val thresholdPct: Int = 75,
    val rows: List<AttendanceSummaryDto> = emptyList(),
    val unverified: List<AttendanceSessionDto> = emptyList(),
)

@Serializable
data class SubmitOfflineResult(
    val batchId: String? = null,
    val version: Int = 0,
    val sessionId: String? = null,
    val matched: Int = 0,
    val conflicts: Int = 0,
    val teacherSessionMissing: Boolean = false,
    val session: AttendanceSessionDto? = null,
)

@Serializable
data class ShareRequests(
    val incoming: List<NoteShareRequestDto> = emptyList(),
    val outgoing: List<NoteShareRequestDto> = emptyList(),
)

@Serializable
data class MyStaffOverview(
    val today: String? = null,
    val year: Int = 0,
    val daily: List<StaffDailyAttendanceDto> = emptyList(),
    val balances: List<LeaveBalanceOverviewDto> = emptyList(),
    val leaveTypes: List<LeaveTypeDto> = emptyList(),
    val requests: List<LeaveRequestDto> = emptyList(),
    val regularizations: List<StaffRegularizationRequestDto> = emptyList(),
    val events: List<StaffPunchEventDto> = emptyList(),
)

@Serializable
data class StaffAdminOverview(
    val today: String? = null,
    val shifts: List<StaffShiftDto> = emptyList(),
    val leaveTypes: List<LeaveTypeDto> = emptyList(),
    val staff: List<StaffOverviewRowDto> = emptyList(),
    val pendingLeaves: List<LeaveRequestDto> = emptyList(),
    val pendingRegularizations: List<StaffRegularizationRequestDto> = emptyList(),
)

@Serializable
data class FeeStudentOverview(
    val invoices: List<FeeInvoiceDto> = emptyList(),
    val payments: List<FeePaymentDto> = emptyList(),
    val references: List<PaymentReferenceDto> = emptyList(),
)

@Serializable
data class FeeAdminOverview(
    val summary: FeeSummaryDto = FeeSummaryDto(),
    val references: List<PaymentReferenceDto> = emptyList(),
    val recentPayments: List<FeePaymentDto> = emptyList(),
)

@Serializable
data class NotificationsOverview(
    val notifications: List<NotificationDto> = emptyList(),
    val unreadCount: Int = 0,
    val actionCount: Int = 0,
)

@Serializable
data class PollResults(
    val poll: PollDto? = null,
    val results: List<PollResultOptionDto> = emptyList(),
    val totalResponses: Int = 0,
    val responses: List<PollResponseRowDto> = emptyList(),
    val isAnonymous: Boolean = true,
)

@Serializable
data class PollLists(
    val created: List<PollDto> = emptyList(),
    val visible: List<PollDto> = emptyList(),
)
