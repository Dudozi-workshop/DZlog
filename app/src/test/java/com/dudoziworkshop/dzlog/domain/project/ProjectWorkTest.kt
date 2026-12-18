package com.dudoziworkshop.dzlog.domain.project

import org.junit.Assert.*
import org.junit.Test

class ProjectWorkTest {
    @Test fun automaticProjectsAreBrowsableButNeverManualChoices() {
        val date = "2026.12.18"
        val registry = CaptureProjectRegistry().createProject("custom", date, 1)
        val daily = registry.dailyTarget(date, 2, "a").copy(title = "이름 변경")
        val custom = requireNotNull(registry.find("custom"))
        val projects = listOf(daily, custom, custom.copy(id = "closed", completedAt = 3))
        assertEquals(listOf(custom), projects.openProjects(selectionMode = true))
        assertEquals(listOf(daily, custom), projects.openProjects(selectionMode = false))
        assertTrue(listOf(daily).openProjects(selectionMode = true).isEmpty())
    }

    @Test fun dayChangesAtLocalMidnight() {
        val midnight = java.util.GregorianCalendar(2026, java.util.Calendar.DECEMBER, 18).timeInMillis
        assertEquals("2026.12.17", shutterDay(midnight - 1))
        assertEquals("2026.12.18", shutterDay(midnight))
    }

    @Test fun counterProofAndCollisionSuffix() {
        val shots = listOf(
            WorkShot("a", "드래퍼_700_001.jpg", 2, 1),
            WorkShot("b", "드래퍼_700_003 (2).jpg", 3, 3),
            WorkShot("c", "드래퍼_700_003.jpg", 1, 3),
            WorkShot("d", "드래퍼_900_003.jpg", 4, 3),
        )
        val groups = projectWork(shots)
        assertEquals(2, groups.size)
        val first = groups.first()
        assertEquals("드래퍼_700", first.title)
        assertEquals("b", first.latest.uri)
        assertEquals(3, first.count)
        assertEquals("001, 003", first.ranges)
        assertEquals("002", first.gaps)
    }

    @Test fun legacyAndRenamedNumbersStayIntact() {
        assertEquals("Duke_700", WorkShot("a", "Duke_700.jpg", 2, null).groupName())
        assertEquals("Duke_900", WorkShot("b", "Duke_900.jpg", 2, 7).groupName())
        assertEquals("", projectWork(listOf(WorkShot("c", "A_042.jpg", 0, 42))).single().gaps)
    }

    @Test fun dailyIsIndependentOfSelectionAndNeverRecyclesDeletedIdentity() {
        val day = "2026.12.17"
        val empty = CaptureProjectRegistry().createProject("custom", day, 0).selectProject("custom")
        val first = empty.dailyTarget(day, 1, "a")
        val registry = empty.copy(projects = empty.projects + first)
        assertEquals("custom", registry.activeId)
        assertEquals(first, registry.dailyTarget(day, 2, "b"))
        assertNotEquals(first.id, registry.dailyTarget("2026.12.18", 3, "c").id)
        assertNotEquals(first.id, registry.deleteProject(first.id).dailyTarget(day, 4, "d").id)
        assertNotEquals(first.id, registry.completeProject(first.id, 5).dailyTarget(day, 6, "e").id)
    }
}
