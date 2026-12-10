package com.kartik.studentorganizer.navigation

object Routes {
    const val Splash = "splash"
    const val Onboarding = "onboarding"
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
