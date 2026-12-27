package com.kartik.studentorganizer.navigation

object Routes {
    const val Splash = "splash"
    const val Onboarding = "onboarding"

    // First-run and later mode choice. Self mode uses the local routes below;
    // Organization mode uses the portal routes.
    const val ModeChoice = "mode-choice"

    // Organization mode (Supabase-backed; never reached from Self mode).
    const val RoleChoice = "organization/roles"
    const val StudentLogin = "organization/student/login"
    const val FacultyLogin = "organization/faculty/login"
    const val AdministrationLogin = "organization/administration/login"
    const val OrganizationGate = "organization/gate"
    const val NewPassword = "organization/new-password"
    const val StudentShell = "organization/student/shell"
    const val FacultyShell = "organization/faculty/shell"
    const val AdministrationShell = "organization/administration/shell"

    // Self mode (existing local Room account and personal organiser).
    const val Auth = "auth"
    const val ProfileSetup = "setup?editing={editing}"
    const val Main = "main"
    const val Profile = "profile"

    fun profileSetup(editing: Boolean = false): String = "setup?editing=$editing"
}

object TabRoutes {
    const val Home = "tab/home"
    const val Courses = "tab/courses"
    const val Notes = "tab/notes"
    const val Calendar = "tab/calendar"
    const val Assignments = "tab/assignments"
}
