package com.kartik.studentorganizer.core.data.repository

import com.kartik.studentorganizer.core.remote.AcademicYearDto
import com.kartik.studentorganizer.core.remote.ActiveStudySessionDto
import com.kartik.studentorganizer.core.remote.AdmissionEnquiryDto
import com.kartik.studentorganizer.core.remote.AnnouncementDto
import com.kartik.studentorganizer.core.remote.AttendanceMarkResultDto
import com.kartik.studentorganizer.core.remote.AttendanceReportResult
import com.kartik.studentorganizer.core.remote.AttendanceSessionDto
import com.kartik.studentorganizer.core.remote.AttendanceStartResult
import com.kartik.studentorganizer.core.remote.AttendanceSummaryDto
import com.kartik.studentorganizer.core.remote.BranchDto
import com.kartik.studentorganizer.core.remote.ConcessionDto
import com.kartik.studentorganizer.core.remote.EnrollmentDto
import com.kartik.studentorganizer.core.remote.FeeAdjustmentDto
import com.kartik.studentorganizer.core.remote.FeeAdminOverview
import com.kartik.studentorganizer.core.remote.FeeHeadDto
import com.kartik.studentorganizer.core.remote.FeeInvoiceDto
import com.kartik.studentorganizer.core.remote.FeePaymentDto
import com.kartik.studentorganizer.core.remote.FeeStructureDto
import com.kartik.studentorganizer.core.remote.FeeSummaryDto
import com.kartik.studentorganizer.core.remote.FeeStudentOverview
import com.kartik.studentorganizer.core.remote.HolidayDto
import com.kartik.studentorganizer.core.remote.InstitutionConfigDto
import com.kartik.studentorganizer.core.remote.LeaveBalanceDto
import com.kartik.studentorganizer.core.remote.LeaveBalanceOverviewDto
import com.kartik.studentorganizer.core.remote.LeaveRequestDto
import com.kartik.studentorganizer.core.remote.LeaveTypeDto
import com.kartik.studentorganizer.core.remote.MyStaffOverview
import com.kartik.studentorganizer.core.remote.NoteDeliveryDto
import com.kartik.studentorganizer.core.remote.NoteDto
import com.kartik.studentorganizer.core.remote.NoteShareRequestDto
import com.kartik.studentorganizer.core.remote.NotificationDto
import com.kartik.studentorganizer.core.remote.NotificationsOverview
import com.kartik.studentorganizer.core.remote.OfferingDto
import com.kartik.studentorganizer.core.remote.OfferingTeacherDto
import com.kartik.studentorganizer.core.remote.OfflineAttendanceBatchDto
import com.kartik.studentorganizer.core.remote.PaymentReferenceDto
import com.kartik.studentorganizer.core.remote.PollDto
import com.kartik.studentorganizer.core.remote.PollLists
import com.kartik.studentorganizer.core.remote.PollResponseRowDto
import com.kartik.studentorganizer.core.remote.PollResultOptionDto
import com.kartik.studentorganizer.core.remote.PollResults
import com.kartik.studentorganizer.core.remote.PortalModule
import com.kartik.studentorganizer.core.remote.PortalOkDto
import com.kartik.studentorganizer.core.remote.decodeJsonList
import com.kartik.studentorganizer.core.remote.PortalUserDto
import com.kartik.studentorganizer.core.remote.ProgrammeDto
import com.kartik.studentorganizer.core.remote.QrTokenDto
import com.kartik.studentorganizer.core.remote.ReconciliationCaseDto
import com.kartik.studentorganizer.core.remote.RegistrationApprovalDto
import com.kartik.studentorganizer.core.remote.RegistrationRequestDto
import com.kartik.studentorganizer.core.remote.SectionDto
import com.kartik.studentorganizer.core.remote.SessionDetail
import com.kartik.studentorganizer.core.remote.SessionRosterRowDto
import com.kartik.studentorganizer.core.remote.ShareRequests
import com.kartik.studentorganizer.core.remote.StaffAdminOverview
import com.kartik.studentorganizer.core.remote.StaffDailyAttendanceDto
import com.kartik.studentorganizer.core.remote.StaffOverviewRowDto
import com.kartik.studentorganizer.core.remote.StaffPunchEventDto
import com.kartik.studentorganizer.core.remote.StaffRegularizationRequestDto
import com.kartik.studentorganizer.core.remote.StaffShiftDto
import com.kartik.studentorganizer.core.remote.StudentAttendanceOverview
import com.kartik.studentorganizer.core.remote.StudentAttendanceRecentDto
import com.kartik.studentorganizer.core.remote.StudentCourseEnrollmentDto
import com.kartik.studentorganizer.core.remote.StudentProfileDto
import com.kartik.studentorganizer.core.remote.StudentSearchDto
import com.kartik.studentorganizer.core.remote.StudySessionDto
import com.kartik.studentorganizer.core.remote.SubjectDto
import com.kartik.studentorganizer.core.remote.SubmitOfflineResult
import com.kartik.studentorganizer.core.remote.TeacherProfileDto
import com.kartik.studentorganizer.core.remote.TermDto
import com.kartik.studentorganizer.core.remote.TimetableSlotDto
import com.kartik.studentorganizer.core.remote.arr
import com.kartik.studentorganizer.core.remote.bool
import com.kartik.studentorganizer.core.remote.field
import com.kartik.studentorganizer.core.remote.fieldList
import com.kartik.studentorganizer.core.remote.invokePortalFunction
import com.kartik.studentorganizer.core.remote.invokePortalGateway
import com.kartik.studentorganizer.core.remote.int
import com.kartik.studentorganizer.core.remote.long
import com.kartik.studentorganizer.core.remote.portalRpcList
import com.kartik.studentorganizer.core.remote.portalSelect
import com.kartik.studentorganizer.core.remote.string
import com.kartik.studentorganizer.core.remote.stringList
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Data owner for every Organization-mode portal screen.
 *
 * Authoritative writes go through the single `portal-api` Edge Function
 * ([call]); reads are RLS-scoped PostgREST selects ([portalSelect]) or narrow
 * read RPCs. Nothing here is reachable from Self mode: the repository is
 * lazily built from the Supabase client in [com.kartik.studentorganizer.AppContainer]
 * and only portal ViewModels receive it.
 */
class PortalRepository(
    private val client: SupabaseClient?,
) {
    val isAvailable: Boolean get() = client != null

    private fun requireClient(): SupabaseClient = client
        ?: throw com.kartik.studentorganizer.core.remote.PortalException(
            "ClassNest isn't connected to a backend in this build yet.",
            "NOT_CONFIGURED",
        )

    // -----------------------------------------------------------------------
    // Gateway + decode helpers
    // -----------------------------------------------------------------------

    private suspend fun call(
        module: PortalModule,
        op: String,
        params: Map<String, Any?> = emptyMap(),
    ): JsonObject = requireClient().invokePortalGateway(module, op, params)

    private suspend fun okCall(
        module: PortalModule,
        op: String,
        params: Map<String, Any?> = emptyMap(),
    ) {
        call(module, op, params)
    }

    private suspend fun invokeFunction(function: String, body: JsonObject): JsonObject =
        requireClient().invokePortalFunction(function, body)

    // -----------------------------------------------------------------------
    // Registration approval + admission enquiries (dedicated Edge Functions)
    // -----------------------------------------------------------------------

    /** Approves a pending student registration; returns the student's roll number if assigned. */
    suspend fun approveRegistration(
        userId: String,
        decisionNote: String? = null,
        enquiryId: String? = null,
        rollNumber: String? = null,
    ): RegistrationApprovalDto {
        val json = invokeFunction(
            "approve-student",
            buildJsonObject {
                put("user_id", userId)
                decisionNote?.takeIf { it.isNotBlank() }?.let { put("decision_note", it) }
                enquiryId?.takeIf { it.isNotBlank() }?.let { put("enquiry_id", it) }
                rollNumber?.takeIf { it.isNotBlank() }?.let { put("roll_number", it) }
            },
        )
        return RegistrationApprovalDto(
            ok = json.bool("ok") ?: true,
            userId = json.string("user_id") ?: userId,
            status = json.string("status") ?: "ACTIVE",
            active = json.bool("active") ?: true,
            rollNumber = json.string("roll_number") ?: json.string("roll"),
            coursesAdded = json.int("courses_added") ?: 0,
        )
    }

    suspend fun rejectRegistration(userId: String, reason: String) {
        invokeFunction(
            "reject-student",
            buildJsonObject {
                put("user_id", userId)
                put("reason", reason)
            },
        )
    }

    suspend fun raiseAdmissionEnquiry(
        registrationUserId: String? = null,
        name: String? = null,
        email: String? = null,
        phone: String? = null,
        note: String? = null,
        followUpAt: String? = null,
    ): String? {
        val json = invokeFunction(
            "raise-admission-enquiry",
            buildJsonObject {
                registrationUserId?.takeIf { it.isNotBlank() }?.let { put("registration_user_id", it) }
                name?.takeIf { it.isNotBlank() }?.let { put("name", it) }
                email?.takeIf { it.isNotBlank() }?.let { put("email", it) }
                phone?.takeIf { it.isNotBlank() }?.let { put("phone", it) }
                note?.takeIf { it.isNotBlank() }?.let { put("note", it) }
                followUpAt?.takeIf { it.isNotBlank() }?.let { put("follow_up_at", it) }
            },
        )
        val enquiry = json["enquiry"] as? JsonObject
        return (enquiry?.string("id")) ?: json.string("enquiry_id") ?: json.string("id")
    }

    // -----------------------------------------------------------------------
    // Shared: devices
    // -----------------------------------------------------------------------

    suspend fun syncDevice(deviceId: String, fcmToken: String? = null, appVersion: String? = null) {
        okCall(
            PortalModule.NOTES,
            "sync_device",
            buildMap {
                put("device_id", deviceId)
                fcmToken?.let { put("fcm_token", it) }
                appVersion?.let { put("app_version", it) }
            },
        )
    }

    suspend fun removeDevice(deviceId: String) {
        okCall(PortalModule.NOTES, "remove_device", mapOf("device_id" to deviceId))
    }

    // -----------------------------------------------------------------------
    // People, registration and profile
    // -----------------------------------------------------------------------

    suspend fun updateMyProfile(
        phone: String? = null,
        dateOfBirth: String? = null,
        guardianName: String? = null,
        guardianPhone: String? = null,
        address: String? = null,
        admissionYear: Int? = null,
    ) {
        okCall(
            PortalModule.PEOPLE,
            "update_my_profile",
            mapOf(
                "phone" to phone,
                "date_of_birth" to dateOfBirth,
                "guardian_name" to guardianName,
                "guardian_phone" to guardianPhone,
                "address" to address,
                "admission_year" to admissionYear,
            ),
        )
    }

    suspend fun updateEnquiry(
        enquiryId: String,
        status: String,
        note: String? = null,
        followUpAt: String? = null,
    ) {
        okCall(
            PortalModule.PEOPLE,
            "update_enquiry",
            mapOf(
                "enquiry_id" to enquiryId,
                "status" to status,
                "note" to note,
                "follow_up_at" to followUpAt,
            ),
        )
    }

    suspend fun createTeacher(
        userId: String,
        name: String,
        email: String,
        employeeId: String? = null,
        designation: String? = null,
        branchId: String? = null,
        joinDate: String? = null,
    ) {
        okCall(
            PortalModule.PEOPLE,
            "create_teacher",
            mapOf(
                "user_id" to userId,
                "name" to name,
                "email" to email,
                "employee_id" to employeeId,
                "designation" to designation,
                "branch_id" to branchId,
                "join_date" to joinDate,
            ),
        )
    }

    suspend fun setUserStatus(userId: String, action: String, reason: String? = null) {
        okCall(
            PortalModule.PEOPLE,
            "set_user_status",
            mapOf("user_id" to userId, "action" to action, "reason" to reason),
        )
    }

    suspend fun pendingRegistrations(): List<RegistrationRequestDto> =
        requireClient().portalSelect(
            "registration_requests",
            "user_id,name,email,phone,desired_programme_id,desired_term_id,desired_roll_number,status,submitted_at,reviewed_by,reviewed_at,decision_note,enquiry_id,enrollment_id,updated_at",
        )

    suspend fun admissionEnquiries(): List<AdmissionEnquiryDto> =
        requireClient().portalSelect(
            "admission_enquiries",
            "id,name,email,phone,user_id,registration_user_id,desired_programme_id,desired_term_id,source,status,notes,follow_up_at,created_by,created_at,updated_at,converted_user_id",
        )

    suspend fun users(): List<PortalUserDto> =
        requireClient().portalSelect(
            "users",
            "id,role,active,status,name,email,roll_number,employee_id,programme_id,term_id,active_device_id,last_login_at,created_at,updated_at",
        )

    suspend fun searchStudents(query: String): List<StudentSearchDto> =
        requireClient().portalRpcList("search_students", buildJsonObject { put("p_query", query) })

    suspend fun myStudentProfile(userId: String): StudentProfileDto? =
        requireClient().portalSelect<StudentProfileDto>(
            "student_profiles",
            "user_id,date_of_birth,phone,guardian_name,guardian_phone,address,admission_year,updated_at",
        ).firstOrNull { it.userId == userId }

    suspend fun studentProfiles(): List<StudentProfileDto> =
        requireClient().portalSelect(
            "student_profiles",
            "user_id,date_of_birth,phone,guardian_name,guardian_phone,address,admission_year,updated_at",
        )

    suspend fun teacherProfiles(): List<TeacherProfileDto> =
        requireClient().portalSelect(
            "teacher_profiles",
            "user_id,employee_id,designation,branch_id,join_date,status,updated_at",
        )

    // -----------------------------------------------------------------------
    // Academics
    // -----------------------------------------------------------------------

    suspend fun upsertYear(
        name: String,
        startDate: String,
        endDate: String,
        activate: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_year",
        buildMap {
            put("name", name)
            put("start_date", startDate)
            put("end_date", endDate)
            if (activate != null) put("activate", activate)
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertProgramme(
        code: String,
        name: String,
        durationTerms: Int? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_programme",
        buildMap {
            put("code", code)
            put("name", name)
            durationTerms?.let { put("duration_terms", it) }
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertBranch(
        programmeId: String,
        code: String,
        name: String,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_branch",
        buildMap {
            put("programme_id", programmeId)
            put("code", code)
            put("name", name)
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertTerm(
        programmeId: String,
        number: Int,
        label: String,
        kind: String? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_term",
        buildMap {
            put("programme_id", programmeId)
            put("number", number)
            put("label", label)
            kind?.let { put("kind", it) }
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertSection(
        academicYearId: String?,
        programmeId: String,
        branchId: String? = null,
        yearOfStudy: Int? = null,
        classLevel: Int? = null,
        label: String,
        classTeacherId: String? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_section",
        buildMap {
            put("academic_year_id", academicYearId)
            put("programme_id", programmeId)
            put("branch_id", branchId)
            put("year_of_study", yearOfStudy)
            put("class_level", classLevel)
            put("label", label)
            put("class_teacher_id", classTeacherId)
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertSubject(
        programmeId: String,
        termId: String,
        code: String,
        name: String,
        required: Boolean,
        credits: Double? = null,
        primaryTeacherId: String? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_subject",
        buildMap {
            put("programme_id", programmeId)
            put("term_id", termId)
            put("code", code)
            put("name", name)
            put("required", required)
            put("credits", credits)
            put("primary_teacher_id", primaryTeacherId)
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertOffering(
        subjectId: String,
        sectionId: String,
        primaryTeacherId: String? = null,
        status: String? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_offering",
        buildMap {
            put("subject_id", subjectId)
            put("section_id", sectionId)
            put("primary_teacher_id", primaryTeacherId)
            status?.let { put("status", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertSlot(
        offeringId: String,
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        room: String? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "upsert_slot",
        buildMap {
            put("offering_id", offeringId)
            put("day_of_week", dayOfWeek)
            put("start_time", startTime)
            put("end_time", endTime)
            put("room", room)
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun deleteSlot(id: String) =
        okCall(PortalModule.ACADEMICS, "delete_slot", mapOf("id" to id))

    suspend fun enrollStudent(
        studentId: String,
        sectionId: String,
        rollNumber: String,
        programmeId: String? = null,
        termId: String? = null,
        academicYearId: String? = null,
    ) = okCall(
        PortalModule.ACADEMICS,
        "enroll_student",
        mapOf(
            "student_id" to studentId,
            "section_id" to sectionId,
            "roll_number" to rollNumber,
            "programme_id" to programmeId,
            "term_id" to termId,
            "academic_year_id" to academicYearId,
        ),
    )

    suspend fun unenrollStudent(enrollmentId: String) =
        okCall(PortalModule.ACADEMICS, "unenroll_student", mapOf("enrollment_id" to enrollmentId))

    suspend fun addElective(studentId: String, subjectId: String) =
        okCall(PortalModule.ACADEMICS, "add_elective", mapOf("student_id" to studentId, "subject_id" to subjectId))

    suspend fun updateConfig(
        name: String,
        structureType: String,
        termLabel: String,
        allowAdhocSessions: Boolean,
        attendanceThresholdPct: Int,
    ) = okCall(
        PortalModule.ACADEMICS,
        "update_config",
        mapOf(
            "name" to name,
            "structure_type" to structureType,
            "term_label" to termLabel,
            "allow_adhoc_sessions" to allowAdhocSessions,
            "attendance_threshold_pct" to attendanceThresholdPct,
        ),
    )

    suspend fun institutionConfig(): InstitutionConfigDto? =
        requireClient().portalSelect<InstitutionConfigDto>("institution_config").firstOrNull()

    suspend fun academicYears(): List<AcademicYearDto> =
        requireClient().portalSelect("academic_years", "id,name,start_date,end_date,status,created_at")

    suspend fun programmes(): List<ProgrammeDto> =
        requireClient().portalSelect("programmes", "id,code,name,duration_terms,active,created_at")

    suspend fun branches(): List<BranchDto> =
        requireClient().portalSelect("branches", "id,programme_id,code,name,active")

    suspend fun terms(): List<TermDto> =
        requireClient().portalSelect("terms", "id,programme_id,kind,number,label,active")

    suspend fun sections(): List<SectionDto> =
        requireClient().portalSelect(
            "sections",
            "id,academic_year_id,programme_id,branch_id,year_of_study,class_level,label,class_teacher_id,active,created_at",
        )

    suspend fun subjects(): List<SubjectDto> =
        requireClient().portalSelect(
            "subjects",
            "id,code,name,programme_id,term_id,required,credits,active,created_at",
        )

    suspend fun offerings(): List<OfferingDto> =
        requireClient().portalSelect(
            "offerings",
            "id,academic_year_id,subject_id,subject_code,subject_name,term_id,programme_id,branch_id,section_id,year_of_study,status,created_at",
        )

    suspend fun offeringTeachers(): List<OfferingTeacherDto> =
        requireClient().portalSelect("offering_teachers", "offering_id,teacher_id")

    suspend fun timetableSlots(): List<TimetableSlotDto> =
        requireClient().portalSelect(
            "timetable_slots",
            "id,offering_id,section_id,day_of_week,start_time,end_time,room,effective_from,effective_to,active,created_at",
        )

    suspend fun enrollments(): List<EnrollmentDto> =
        requireClient().portalSelect(
            "enrollments",
            "id,academic_year_id,student_id,student_name,roll_number,programme_id,term_id,section_id,branch_id,year_of_study,status,enrolled_at",
        )

    suspend fun myCourseEnrollments(studentId: String): List<StudentCourseEnrollmentDto> =
        requireClient().portalSelect<StudentCourseEnrollmentDto>(
            "student_course_enrollments",
            "student_id,subject_id,term_id,subject_code,subject_name,programme_id,source,active,created_at",
        ).filter { it.studentId == studentId }

    // -----------------------------------------------------------------------
    // Notes
    // -----------------------------------------------------------------------

    suspend fun createBroadcast(
        title: String,
        body: String,
        offeringId: String? = null,
        sectionId: String? = null,
        attachments: List<String> = emptyList(),
    ) = okCall(
        PortalModule.NOTES,
        "create_broadcast",
        buildMap {
            put("title", title)
            put("body", body)
            put("attachments", attachments)
            offeringId?.let { put("offering_id", it) }
            sectionId?.let { put("section_id", it) }
        },
    )

    suspend fun updateBroadcast(
        noteId: String,
        title: String,
        body: String,
        attachments: List<String>? = null,
    ) = okCall(
        PortalModule.NOTES,
        "update_broadcast",
        buildMap {
            put("note_id", noteId)
            put("title", title)
            put("body", body)
            attachments?.let { put("attachments", it) }
        },
    )

    suspend fun retractBroadcast(noteId: String) =
        okCall(PortalModule.NOTES, "retract_broadcast", mapOf("note_id" to noteId))

    suspend fun createPrivate(
        title: String,
        body: String,
        attachments: List<String> = emptyList(),
    ) {
        call(
            PortalModule.NOTES,
            "create_private",
            mapOf("title" to title, "body" to body, "attachments" to attachments),
        )
    }

    suspend fun updatePrivate(
        noteId: String,
        title: String,
        body: String,
        attachments: List<String>? = null,
    ) = okCall(
        PortalModule.NOTES,
        "update_private",
        buildMap {
            put("note_id", noteId)
            put("title", title)
            put("body", body)
            attachments?.let { put("attachments", it) }
        },
    )

    suspend fun deletePrivate(noteId: String) =
        okCall(PortalModule.NOTES, "delete_private", mapOf("note_id" to noteId))

    suspend fun requestShare(noteId: String, toUserId: String, message: String? = null) {
        call(
            PortalModule.NOTES,
            "request_share",
            buildMap {
                put("note_id", noteId)
                put("to_user_id", toUserId)
                message?.let { put("message", it) }
            },
        )
    }

    suspend fun listShareRequests(): ShareRequests {
        val json = call(PortalModule.NOTES, "list_share_requests")
        val incoming = json["incoming"] ?: JsonArray(emptyList())
        val outgoing = json["outgoing"] ?: JsonArray(emptyList())
        return ShareRequests(
            incoming = decodeJsonList<NoteShareRequestDto>(incoming),
            outgoing = decodeJsonList<NoteShareRequestDto>(outgoing),
        )
    }

    suspend fun respondShare(requestId: String, action: String): String? {
        val json = call(
            PortalModule.NOTES,
            "respond_share",
            mapOf("request_id" to requestId, "action" to action),
        )
        return json.string("status")
    }

    suspend fun cancelShare(requestId: String) =
        okCall(PortalModule.NOTES, "cancel_share", mapOf("request_id" to requestId))

    suspend fun markDeliveryRead(noteId: String) =
        okCall(PortalModule.NOTES, "mark_delivery_read", mapOf("note_id" to noteId))

    suspend fun noteAttachmentPaths(noteId: String): List<String> =
        call(PortalModule.NOTES, "note_attachment_paths", mapOf("note_id" to noteId))
            .arr("attachments")?.stringList().orEmpty()

    suspend fun notes(): List<NoteDto> =
        requireClient().portalSelect(
            "notes",
            "id,owner_id,kind,title,body,attachments,subject_id,offering_id,section_id,audience,published_at,revision,status,created_at,updated_at",
        )

    suspend fun noteDeliveries(): List<NoteDeliveryDto> =
        requireClient().portalSelect(
            "note_deliveries",
            "note_id,student_id,subject_id,offering_id,status,delivered_at,read_at",
        )

    // -----------------------------------------------------------------------
    // Self-study
    // -----------------------------------------------------------------------

    suspend fun getActiveStudy(): ActiveStudySessionDto? =
        call(PortalModule.STUDY, "get_active").field("active")

    suspend fun startStudySession(
        subjectId: String? = null,
        focusMode: Boolean = false,
        goalMinutes: Int? = null,
        deviceId: String? = null,
    ): StudyStartResult {
        val json = call(
            PortalModule.STUDY,
            "start_session",
            buildMap {
                subjectId?.let { put("subject_id", it) }
                put("focus_mode", focusMode)
                goalMinutes?.let { put("goal_minutes", it) }
                deviceId?.let { put("device_id", it) }
            },
        )
        return StudyStartResult(
            active = json.field("active"),
            alreadyActive = json.bool("already_active") ?: false,
        )
    }

    suspend fun updateActiveStudy(focusMode: Boolean? = null, goalMinutes: Int? = null): ActiveStudySessionDto? {
        val json = call(
            PortalModule.STUDY,
            "update_active",
            buildMap {
                focusMode?.let { put("focus_mode", it) }
                goalMinutes?.let { put("goal_minutes", it) }
            },
        )
        return json.field("active")
    }

    suspend fun endStudySession(): StudySessionDto? =
        call(PortalModule.STUDY, "end_session").field("session")

    suspend fun logManualStudy(
        startAt: String,
        endAt: String,
        subjectId: String? = null,
        note: String? = null,
        requestKey: String,
    ): ManualStudyResult {
        val json = call(
            PortalModule.STUDY,
            "log_manual",
            buildMap {
                put("start_at", startAt)
                put("end_at", endAt)
                subjectId?.let { put("subject_id", it) }
                note?.let { put("note", it) }
                put("request_key", requestKey)
            },
        )
        return ManualStudyResult(
            session = json.field("session"),
            alreadySaved = json.bool("already_saved") ?: false,
            overlap = json.bool("overlap") ?: false,
        )
    }

    suspend fun deleteStudySession(sessionId: String) =
        okCall(PortalModule.STUDY, "delete_session", mapOf("session_id" to sessionId))

    suspend fun studySessions(): List<StudySessionDto> =
        requireClient().portalSelect(
            "study_sessions",
            "id,student_id,subject_id,start_at,end_at,duration_sec,source,note,device_id,request_key,created_at,updated_at",
        )

    // -----------------------------------------------------------------------
    // Attendance
    // -----------------------------------------------------------------------

    suspend fun startAttendanceSession(offeringId: String, date: String? = null): AttendanceStartResult {
        val json = call(
            PortalModule.ATTENDANCE,
            "start_session",
            buildMap {
                put("offering_id", offeringId)
                date?.let { put("date", it) }
            },
        )
        return AttendanceStartResult(
            session = json.field<AttendanceSessionDto>("session")
                ?: throw com.kartik.studentorganizer.core.remote.PortalException(
                    "ClassNest didn't return the attendance session. Please try again.",
                ),
            qr = json.field("qr"),
            alreadyOpen = json.bool("already_open") ?: false,
            serverNow = json.string("server_now"),
        )
    }

    suspend fun rotateQr(sessionId: String): QrTokenDto? =
        call(PortalModule.ATTENDANCE, "rotate_qr", mapOf("session_id" to sessionId)).field("qr")

    suspend fun endAttendanceSession(sessionId: String): AttendanceSessionDto? =
        call(PortalModule.ATTENDANCE, "end_session", mapOf("session_id" to sessionId)).field("session")

    suspend fun markManualException(
        sessionId: String,
        studentId: String,
        status: String,
        reason: String? = null,
    ) = okCall(
        PortalModule.ATTENDANCE,
        "mark_manual_exception",
        buildMap {
            put("session_id", sessionId)
            put("student_id", studentId)
            put("status", status)
            reason?.let { put("reason", it) }
        },
    )

    private suspend fun markAttendanceRaw(qrPayload: String, deviceId: String): AttendanceMarkResultDto {
        val json = call(
            PortalModule.ATTENDANCE,
            "mark_attendance",
            mapOf("qr_payload" to qrPayload, "device_id" to deviceId),
        )
        return AttendanceMarkResultDto(
            ok = json.bool("ok") ?: false,
            error = json.string("error"),
            status = json.string("status"),
            markedAt = json.string("marked_at"),
            subjectCode = json.string("subject_code"),
            subjectName = json.string("subject_name"),
            alreadyMarked = json.bool("already_marked") ?: false,
        )
    }

    suspend fun markAttendance(qrPayload: String, deviceId: String): AttendanceMarkResultDto =
        markAttendanceRaw(qrPayload, deviceId)

    suspend fun studentAttendanceOverview(): StudentAttendanceOverview {
        val json = call(PortalModule.ATTENDANCE, "student_overview")
        return StudentAttendanceOverview(
            thresholdPct = json.int("threshold_pct") ?: 75,
            pendingCount = json.int("pending_count") ?: 0,
            summaries = json.fieldList("summaries"),
            recent = json.fieldList("recent"),
        )
    }

    suspend fun submitOfflineAttendance(
        offeringId: String,
        date: String,
        entries: List<OfflineAttendanceEntry>,
        source: String = "PHYSICAL_ROLLCALL",
        reason: String? = null,
        sheetRef: String? = null,
        note: String? = null,
    ): SubmitOfflineResult {
        val entriesJson = buildJsonArray {
            entries.forEach { entry ->
                add(
                    buildJsonObject {
                        put("student_id", entry.studentId)
                        put("status", entry.status)
                        entry.reason?.takeIf { it.isNotBlank() }?.let { put("reason", it) }
                    },
                )
            }
        }
        val json = call(
            PortalModule.ATTENDANCE,
            "submit_offline_attendance",
            buildMap {
                put("offering_id", offeringId)
                put("date", date)
                put("entries", entriesJson)
                put("source", source)
                reason?.let { put("reason", it) }
                sheetRef?.let { put("sheet_ref", it) }
                note?.let { put("note", it) }
            },
        )
        return SubmitOfflineResult(
            batchId = json.string("batch_id"),
            version = json.int("version") ?: 0,
            sessionId = json.string("session_id"),
            matched = json.int("matched") ?: 0,
            conflicts = json.int("conflicts") ?: 0,
            teacherSessionMissing = json.bool("teacher_session_missing") ?: false,
            session = json.field("session"),
        )
    }

    suspend fun resolveCase(caseId: String, resolution: String, note: String? = null) =
        okCall(
            PortalModule.ATTENDANCE,
            "resolve_case",
            buildMap {
                put("case_id", caseId)
                put("resolution", resolution)
                note?.let { put("note", it) }
            },
        )

    suspend fun correctFinalAttendance(
        sessionId: String,
        studentId: String,
        afterStatus: String,
        reason: String,
    ) = okCall(
        PortalModule.ATTENDANCE,
        "correct_final_attendance",
        mapOf(
            "session_id" to sessionId,
            "student_id" to studentId,
            "after_status" to afterStatus,
            "reason" to reason,
        ),
    )

    suspend fun resetStudentDevice(studentId: String) =
        okCall(PortalModule.ATTENDANCE, "reset_student_device", mapOf("student_id" to studentId))

    suspend fun upsertHoliday(date: String, name: String, academicYearId: String? = null): String? =
        call(
            PortalModule.ATTENDANCE,
            "upsert_holiday",
            buildMap {
                put("date", date)
                put("name", name)
                academicYearId?.let { put("academic_year_id", it) }
            },
        ).string("id")

    suspend fun deleteHoliday(id: String) =
        okCall(PortalModule.ATTENDANCE, "delete_holiday", mapOf("id" to id))

    suspend fun sessionDetail(sessionId: String): SessionDetail {
        val json = call(PortalModule.ATTENDANCE, "session_detail", mapOf("session_id" to sessionId))
        return SessionDetail(
            session = json.field("session"),
            roster = json.fieldList("roster"),
            openCases = json.fieldList("open_cases"),
            batches = json.fieldList("batches"),
        )
    }

    suspend fun listAttendanceSessions(
        offeringId: String? = null,
        status: String? = null,
        limit: Int? = null,
    ): List<AttendanceSessionDto> {
        val json = call(
            PortalModule.ATTENDANCE,
            "list_sessions",
            buildMap {
                offeringId?.let { put("offering_id", it) }
                status?.let { put("status", it) }
                limit?.let { put("limit", it) }
            },
        )
        return decodeJsonList<AttendanceSessionDto>(
            json["sessions"] ?: JsonArray(emptyList()),
        )
    }

    suspend fun listReconciliationCases(status: String? = null): List<ReconciliationCaseDto> {
        val json = call(
            PortalModule.ATTENDANCE,
            "list_cases",
            buildMap { status?.let { put("status", it) } },
        )
        return decodeJsonList<ReconciliationCaseDto>(
            json["cases"] ?: JsonArray(emptyList()),
        )
    }

    suspend fun attendanceReport(): AttendanceReportResult {
        val json = call(PortalModule.ATTENDANCE, "attendance_report")
        return AttendanceReportResult(
            thresholdPct = json.int("threshold_pct") ?: 75,
            rows = decodeJsonList<AttendanceSummaryDto>(
                json["rows"] ?: JsonArray(emptyList()),
            ),
            unverified = decodeJsonList<AttendanceSessionDto>(
                json["unverified"] ?: JsonArray(emptyList()),
            ),
        )
    }

    suspend fun holidays(): List<HolidayDto> =
        requireClient().portalSelect("holidays", "id,academic_year_id,date,name,created_at")

    // -----------------------------------------------------------------------
    // Staff
    // -----------------------------------------------------------------------

    suspend fun punch(type: String, requestId: String, deviceId: String? = null) =
        okCall(
            PortalModule.STAFF,
            "punch",
            buildMap {
                put("type", type)
                put("request_id", requestId)
                deviceId?.let { put("device_id", it) }
            },
        )

    suspend fun myStaffOverview(): MyStaffOverview {
        val json = call(PortalModule.STAFF, "my_staff_overview")
        val events: List<StaffPunchEventDto> = json["events"]
            ?.let { decodeJsonList<StaffPunchEventDto>( it) }
            .orEmpty()
        return MyStaffOverview(
            today = json.string("today"),
            year = json.int("year") ?: 0,
            daily = json.fieldList("daily"),
            balances = json.fieldList("balances"),
            leaveTypes = json.fieldList("leave_types"),
            requests = json.fieldList("requests"),
            regularizations = json.fieldList("regularizations"),
            events = events,
        )
    }

    suspend fun requestLeave(
        typeId: String,
        fromDate: String,
        toDate: String,
        halfDay: String = "NONE",
        reason: String,
        attachmentPath: String? = null,
        attachmentName: String? = null,
        attachmentContentType: String? = null,
        attachmentSize: Long? = null,
    ) = okCall(
        PortalModule.STAFF,
        "request_leave",
        buildMap {
            put("type_id", typeId)
            put("from_date", fromDate)
            put("to_date", toDate)
            put("half_day", halfDay)
            put("reason", reason)
            attachmentPath?.let { put("attachment_path", it) }
            attachmentName?.let { put("attachment_name", it) }
            attachmentContentType?.let { put("attachment_content_type", it) }
            attachmentSize?.let { put("attachment_size", it) }
        },
    )

    suspend fun cancelLeave(requestId: String) =
        okCall(PortalModule.STAFF, "cancel_leave", mapOf("request_id" to requestId))

    suspend fun requestRegularization(
        date: String,
        requestedInAt: String? = null,
        requestedOutAt: String? = null,
        reason: String,
    ) = okCall(
        PortalModule.STAFF,
        "request_regularization",
        buildMap {
            put("date", date)
            requestedInAt?.let { put("requested_in_at", it) }
            requestedOutAt?.let { put("requested_out_at", it) }
            put("reason", reason)
        },
    )

    suspend fun upsertShift(
        name: String,
        startTime: String,
        endTime: String,
        lateGraceMin: Int? = null,
        halfDayMinMinutes: Int? = null,
        workingDays: List<Int>? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.STAFF,
        "upsert_shift",
        buildMap {
            put("name", name)
            put("start_time", startTime)
            put("end_time", endTime)
            lateGraceMin?.let { put("late_grace_min", it) }
            halfDayMinMinutes?.let { put("half_day_min_minutes", it) }
            workingDays?.let { put("working_days", it) }
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertLeaveType(
        code: String,
        name: String,
        paid: Boolean? = null,
        requiresDocument: Boolean? = null,
        halfDayAllowed: Boolean? = null,
        annualEntitlementDays: Double? = null,
        displayOrder: Int? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.STAFF,
        "upsert_leave_type",
        buildMap {
            put("code", code)
            put("name", name)
            paid?.let { put("paid", it) }
            requiresDocument?.let { put("requires_document", it) }
            halfDayAllowed?.let { put("half_day_allowed", it) }
            annualEntitlementDays?.let { put("annual_entitlement_days", it) }
            displayOrder?.let { put("display_order", it) }
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun decideLeave(requestId: String, decision: String, note: String? = null) =
        okCall(
            PortalModule.STAFF,
            "decide_leave",
            buildMap {
                put("request_id", requestId)
                put("decision", decision)
                note?.let { put("note", it) }
            },
        )

    suspend fun decideRegularization(requestId: String, decision: String, note: String? = null) =
        okCall(
            PortalModule.STAFF,
            "decide_regularization",
            buildMap {
                put("request_id", requestId)
                put("decision", decision)
                note?.let { put("note", it) }
            },
        )

    suspend fun staffOverview(): StaffAdminOverview {
        val json = call(PortalModule.STAFF, "staff_overview")
        return StaffAdminOverview(
            today = json.string("today"),
            shifts = json.fieldList("shifts"),
            leaveTypes = json.fieldList("leave_types"),
            staff = json.fieldList("staff"),
            pendingLeaves = json.fieldList("pending_leaves"),
            pendingRegularizations = json.fieldList("pending_regularizations"),
        )
    }

    suspend fun staffShifts(): List<StaffShiftDto> =
        requireClient().portalSelect("staff_shifts", "id,name,start_time,end_time,late_grace_min,half_day_min_minutes,working_days,active,created_at")

    suspend fun staffLeaveTypes(): List<LeaveTypeDto> =
        requireClient().portalSelect(
            "leave_types",
            "id,code,name,paid,requires_document,half_day_allowed,annual_entitlement_days,display_order,active,created_at",
        )

    // -----------------------------------------------------------------------
    // Fees
    // -----------------------------------------------------------------------

    suspend fun upsertFeeHead(
        code: String,
        name: String,
        category: String,
        refundable: Boolean? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "upsert_fee_head",
        buildMap {
            put("code", code)
            put("name", name)
            put("category", category)
            refundable?.let { put("refundable", it) }
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertConcession(
        code: String,
        name: String,
        category: String? = null,
        defaultAmountPaise: Long? = null,
        defaultPercentBps: Int? = null,
        active: Boolean? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "upsert_concession",
        buildMap {
            put("code", code)
            put("name", name)
            category?.let { put("category", it) }
            defaultAmountPaise?.let { put("default_amount_paise", it) }
            defaultPercentBps?.let { put("default_percent_bps", it) }
            active?.let { put("active", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun upsertStructure(
        name: String,
        items: List<FeeStructureItem>,
        academicYearId: String? = null,
        programmeId: String? = null,
        branchId: String? = null,
        termId: String? = null,
        yearOfStudy: Int? = null,
        paymentLinkUrl: String? = null,
        paymentLinkLabel: String? = null,
        instructions: String? = null,
        id: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "upsert_structure",
        buildMap {
            put(
                "items",
                items.map { item ->
                    buildJsonObject {
                        put("head_name", item.headName)
                        put("amount_paise", item.amountPaise)
                        item.feeHeadId?.let { put("fee_head_id", it) }
                    }
                },
            )
            put("name", name)
            academicYearId?.let { put("academic_year_id", it) }
            programmeId?.let { put("programme_id", it) }
            branchId?.let { put("branch_id", it) }
            termId?.let { put("term_id", it) }
            yearOfStudy?.let { put("year_of_study", it) }
            paymentLinkUrl?.let { put("payment_link_url", it) }
            paymentLinkLabel?.let { put("payment_link_label", it) }
            instructions?.let { put("instructions", it) }
            id?.let { put("id", it) }
        },
    )

    suspend fun activateStructure(structureId: String) =
        okCall(PortalModule.FEES, "activate_structure", mapOf("structure_id" to structureId))

    suspend fun supersedeStructure(
        structureId: String,
        paymentLinkUrl: String? = null,
        paymentLinkLabel: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "supersede_structure",
        buildMap {
            put("structure_id", structureId)
            paymentLinkUrl?.let { put("payment_link_url", it) }
            paymentLinkLabel?.let { put("payment_link_label", it) }
        },
    )

    suspend fun generateInvoices(structureId: String, dueDate: String? = null): Int =
        call(
            PortalModule.FEES,
            "generate_invoices",
            buildMap {
                put("structure_id", structureId)
                dueDate?.let { put("due_date", it) }
            },
        ).int("generated") ?: 0

    suspend fun setInvoicePaymentLink(
        invoiceId: String,
        paymentLinkUrl: String?,
        paymentLinkLabel: String? = null,
        reason: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "set_invoice_payment_link",
        buildMap {
            put("invoice_id", invoiceId)
            put("payment_link_url", paymentLinkUrl)
            paymentLinkLabel?.let { put("payment_link_label", it) }
            reason?.let { put("reason", it) }
        },
    )

    suspend fun recordPayment(
        idempotencyKey: String,
        invoiceId: String,
        amountPaise: Long,
        method: String,
        mode: String,
        referenceNo: String? = null,
        note: String? = null,
        paymentReferenceId: String? = null,
        paidAt: String? = null,
    ): RecordPaymentResult {
        val json = call(
            PortalModule.FEES,
            "record_payment",
            buildMap {
                put("idempotency_key", idempotencyKey)
                put("invoice_id", invoiceId)
                put("amount_paise", amountPaise)
                put("method", method)
                put("mode", mode)
                referenceNo?.let { put("reference_no", it) }
                note?.let { put("note", it) }
                paymentReferenceId?.let { put("payment_reference_id", it) }
                paidAt?.let { put("paid_at", it) }
            },
        )
        return RecordPaymentResult(
            alreadyRecorded = json.bool("already_recorded") ?: false,
            payment = json.field("payment"),
            invoice = json.field("invoice"),
        )
    }

    suspend fun addAdjustment(
        invoiceId: String,
        kind: String,
        amountPaise: Long,
        reason: String,
        concessionId: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "add_adjustment",
        buildMap {
            put("invoice_id", invoiceId)
            put("kind", kind)
            put("amount_paise", amountPaise)
            put("reason", reason)
            concessionId?.let { put("concession_id", it) }
        },
    )

    suspend fun cancelInvoice(invoiceId: String, reason: String) =
        okCall(PortalModule.FEES, "cancel_invoice", mapOf("invoice_id" to invoiceId, "reason" to reason))

    suspend fun reviewPaymentReference(referenceId: String, decision: String, note: String? = null) =
        okCall(
            PortalModule.FEES,
            "review_payment_reference",
            buildMap {
                put("reference_id", referenceId)
                put("decision", decision)
                note?.let { put("note", it) }
            },
        )

    suspend fun submitPaymentReference(
        invoiceId: String,
        amountPaise: Long,
        referenceNo: String,
        note: String? = null,
    ) = okCall(
        PortalModule.FEES,
        "submit_payment_reference",
        buildMap {
            put("invoice_id", invoiceId)
            put("amount_paise", amountPaise)
            put("reference_no", referenceNo)
            note?.let { put("note", it) }
        },
    )

    suspend fun feeStudentOverview(): FeeStudentOverview {
        val json = call(PortalModule.FEES, "student_overview")
        return FeeStudentOverview(
            invoices = decodeJsonList<FeeInvoiceDto>(
                json["invoices"] ?: JsonArray(emptyList()),
            ),
            payments = decodeJsonList<FeePaymentDto>(
                json["payments"] ?: JsonArray(emptyList()),
            ),
            references = decodeJsonList<PaymentReferenceDto>(
                json["references"] ?: JsonArray(emptyList()),
            ),
        )
    }

    suspend fun feeAdminOverview(): FeeAdminOverview {
        val json = call(PortalModule.FEES, "admin_overview")
        return FeeAdminOverview(
            summary = json.field<FeeSummaryDto>("summary") ?: FeeSummaryDto(),
            references = decodeJsonList<PaymentReferenceDto>(
                json["references"] ?: JsonArray(emptyList()),
            ),
            recentPayments = decodeJsonList<FeePaymentDto>(
                json["recent_payments"] ?: JsonArray(emptyList()),
            ),
        )
    }

    suspend fun feeHeads(): List<FeeHeadDto> =
        requireClient().portalSelect("fee_heads", "id,code,name,category,refundable,active,created_at,updated_at")

    suspend fun concessions(): List<ConcessionDto> =
        requireClient().portalSelect("concessions", "id,code,name,category,default_amount_paise,default_percent_bps,active,created_at,updated_at")

    suspend fun feeStructures(): List<FeeStructureDto> =
        requireClient().portalSelect(
            "fee_structures",
            "id,academic_year_id,name,programme_id,branch_id,term_id,year_of_study,items,total_paise,payment_link_url,payment_link_label,instructions,version,root_structure_id,status,created_by,created_at,updated_at",
        )

    suspend fun feeInvoices(): List<FeeInvoiceDto> =
        requireClient().portalSelect(
            "fee_invoices",
            "id,invoice_no,student_id,student_name,roll_number,academic_year_id,section_id,structure_id,structure_version,title,line_items,concessions,total_paise,conceded_paise,paid_paise,balance_paise,due_date,payment_link_url,payment_link_label,instructions,status,created_at,updated_at",
        )

    suspend fun feePayments(): List<FeePaymentDto> =
        requireClient().portalSelect(
            "fee_payments",
            "id,receipt_no,invoice_id,student_id,student_name,amount_paise,method,mode,reference_no,verified_by,status,paid_at,recorded_by,idempotency_key,note,receipt_snapshot,created_at,updated_at",
        )

    suspend fun feeAdjustments(): List<FeeAdjustmentDto> =
        requireClient().portalSelect("fee_adjustments", "id,invoice_id,student_id,kind,concession_id,amount_paise,reason,approved_by,created_at")

    // -----------------------------------------------------------------------
    // Communications
    // -----------------------------------------------------------------------

    suspend fun notificationsOverview(): NotificationsOverview {
        val json = call(PortalModule.COMMUNICATIONS, "notifications_overview")
        return NotificationsOverview(
            notifications = decodeJsonList<NotificationDto>(
                json["notifications"] ?: JsonArray(emptyList()),
            ),
            unreadCount = json.int("unread_count") ?: 0,
            actionCount = json.int("action_count") ?: 0,
        )
    }

    suspend fun markNotificationRead(notificationId: String) =
        okCall(PortalModule.COMMUNICATIONS, "mark_notification_read", mapOf("notification_id" to notificationId))

    suspend fun markAllNotificationsRead() =
        okCall(PortalModule.COMMUNICATIONS, "mark_all_notifications_read")

    suspend fun publishAnnouncement(
        title: String,
        body: String,
        audience: JsonObject,
        pinned: Boolean = false,
        expiresAt: String? = null,
        attachments: List<String> = emptyList(),
    ) = okCall(
        PortalModule.COMMUNICATIONS,
        "publish_announcement",
        buildMap {
            put("title", title)
            put("body", body)
            put("audience", audience)
            put("attachments", attachments)
            put("pinned", pinned)
            expiresAt?.let { put("expires_at", it) }
        },
    )

    suspend fun retractAnnouncement(announcementId: String) =
        okCall(PortalModule.COMMUNICATIONS, "retract_announcement", mapOf("announcement_id" to announcementId))

    suspend fun markAnnouncementRead(announcementId: String) =
        okCall(PortalModule.COMMUNICATIONS, "mark_announcement_read", mapOf("announcement_id" to announcementId))

    suspend fun listAnnouncements(includeRetracted: Boolean = false): List<AnnouncementDto> {
        val json = call(
            PortalModule.COMMUNICATIONS,
            "list_announcements",
            mapOf("include_retracted" to includeRetracted),
        )
        return decodeJsonList<AnnouncementDto>(
            json["announcements"] ?: JsonArray(emptyList()),
        )
    }

    suspend fun createPoll(
        question: String,
        options: List<String>,
        audience: JsonObject,
        description: String? = null,
        allowMultiple: Boolean = false,
        anonymous: Boolean = true,
        opensAt: String? = null,
        closesAt: String,
        publish: Boolean = true,
    ) = okCall(
        PortalModule.COMMUNICATIONS,
        "create_poll",
        buildMap {
            put("question", question)
            put("options", options.map { buildJsonObject { put("text", it) } })
            put("audience", audience)
            put("allow_multiple", allowMultiple)
            put("anonymous", anonymous)
            put("closes_at", closesAt)
            put("publish", publish)
            description?.let { put("description", it) }
            opensAt?.let { put("opens_at", it) }
        },
    )

    suspend fun publishPoll(pollId: String) =
        okCall(PortalModule.COMMUNICATIONS, "publish_poll", mapOf("poll_id" to pollId))

    suspend fun closePoll(pollId: String) =
        okCall(PortalModule.COMMUNICATIONS, "close_poll", mapOf("poll_id" to pollId))

    suspend fun respondPoll(pollId: String, selectedOptionIds: List<String>) =
        okCall(
            PortalModule.COMMUNICATIONS,
            "respond_poll",
            mapOf("poll_id" to pollId, "selected_option_ids" to selectedOptionIds),
        )

    suspend fun pollResults(pollId: String): PollResults {
        val json = call(PortalModule.COMMUNICATIONS, "poll_results", mapOf("poll_id" to pollId))
        return PollResults(
            poll = json.field("poll"),
            results = decodeJsonList<PollResultOptionDto>(
                json["results"] ?: JsonArray(emptyList()),
            ),
            totalResponses = json.int("total_responses") ?: 0,
            responses = decodeJsonList<PollResponseRowDto>(
                json["responses"] ?: JsonArray(emptyList()),
            ),
            isAnonymous = json.bool("is_anonymous") ?: true,
        )
    }

    suspend fun listPolls(): PollLists {
        val json = call(PortalModule.COMMUNICATIONS, "list_polls")
        return PollLists(
            created = decodeJsonList<PollDto>(
                json["created"] ?: JsonArray(emptyList()),
            ),
            visible = decodeJsonList<PollDto>(
                json["visible"] ?: JsonArray(emptyList()),
            ),
        )
    }

    // -----------------------------------------------------------------------
    // Client-side helpers used by feature ViewModels
    // -----------------------------------------------------------------------

    /** Current device local date in ISO form (`yyyy-MM-dd`). */
    fun todayIso(): String = LocalDate.now().toString()

    /** Server timestamps are ISO-8601 with offset; convert to local date. */
    fun localDateOf(isoTimestamp: String?): LocalDate? {
        val zoned = toLocalZoned(isoTimestamp) ?: return null
        return zoned.toLocalDate()
    }

    /** Formats an ISO timestamp as a short local time such as `9:42 AM`. */
    fun localTimeOf(isoTimestamp: String?, zone: ZoneId = ZoneId.systemDefault()): String? {
        val zoned = toLocalZoned(isoTimestamp) ?: return null
        return zoned.withZoneSameInstant(zone).format(DateTimeFormatter.ofPattern("h:mm a"))
    }

    private fun toLocalZoned(isoTimestamp: String?): ZonedDateTime? {
        if (isoTimestamp.isNullOrBlank()) return null
        runCatching { return java.time.OffsetDateTime.parse(isoTimestamp).toZonedDateTime() }
        runCatching { return java.time.ZonedDateTime.parse(isoTimestamp) }
        runCatching { return java.time.Instant.parse(isoTimestamp).atZone(ZoneId.systemDefault()) }
        runCatching { return LocalDateTime.parse(isoTimestamp).atZone(ZoneId.systemDefault()) }
        return null
    }
}

/** One row of a fee structure draft sent to `upsert_structure`. */
data class FeeStructureItem(
    val headName: String,
    val amountPaise: Long,
    val feeHeadId: String? = null,
)

data class StudyStartResult(
    val active: ActiveStudySessionDto?,
    val alreadyActive: Boolean,
)

data class ManualStudyResult(
    val session: StudySessionDto?,
    val alreadySaved: Boolean,
    val overlap: Boolean,
)

data class RecordPaymentResult(
    val alreadyRecorded: Boolean,
    val payment: FeePaymentDto?,
    val invoice: FeeInvoiceDto?,
)

/** Roster row entered by an admin for offline attendance. */
data class OfflineAttendanceEntry(
    val studentId: String,
    /** `PRESENT` or `ABSENT`. */
    val status: String,
    val reason: String? = null,
)
