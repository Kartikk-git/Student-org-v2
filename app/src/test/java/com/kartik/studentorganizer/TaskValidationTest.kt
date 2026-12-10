package com.kartik.studentorganizer

import com.kartik.studentorganizer.feature.assignments.TaskValidation
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TaskValidationTest {

    @Test
    fun `title is required and length bounded`() {
        assertNotNull(TaskValidation.titleError(""))
        assertNotNull(TaskValidation.titleError("   "))
        assertNotNull(
            TaskValidation.titleError("x".repeat(TaskValidation.MAX_TITLE_LENGTH + 1)),
        )
        assertNull(TaskValidation.titleError("Finish lab report"))
        assertNull(TaskValidation.titleError("x".repeat(TaskValidation.MAX_TITLE_LENGTH)))
    }

    @Test
    fun `description is optional and length bounded`() {
        assertNull(TaskValidation.descriptionError(""))
        assertNull(TaskValidation.descriptionError("Bring graph paper"))
        assertNull(
            TaskValidation.descriptionError(
                "x".repeat(TaskValidation.MAX_DESCRIPTION_LENGTH),
            ),
        )
        assertNotNull(
            TaskValidation.descriptionError(
                "x".repeat(TaskValidation.MAX_DESCRIPTION_LENGTH + 1),
            ),
        )
    }
}
