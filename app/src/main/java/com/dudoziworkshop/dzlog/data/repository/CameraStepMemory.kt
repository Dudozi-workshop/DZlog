package com.dudoziworkshop.dzlog.data.repository

import android.content.Context
import com.dudoziworkshop.dzlog.data.template.toJsonString
import com.dudoziworkshop.dzlog.domain.model.TableTemplateState
import java.util.UUID

/** Each shared template has one current baseline per target. Never revive a stale offset after edits. */
internal class CameraStepMemory(context: Context) {
    private val prefs = context.getSharedPreferences("camera_steps_v1", Context.MODE_PRIVATE)

    internal data class Position(val offset: Int = 0, val follow: Boolean = false)

    private fun key(project: String?, templateId: String) = "${project ?: "general"}/$templateId"
    private fun fingerprint(table: TableTemplateState) =
        UUID.nameUUIDFromBytes(table.toJsonString().toByteArray()).toString()

    fun read(project: String?, templateId: String?, table: TableTemplateState): Position {
        if (templateId == null) return Position()
        val key = key(project, templateId)
        if (prefs.getString(key, null) != fingerprint(table)) return Position()
        return Position(prefs.getInt("$key:step", 0), prefs.getBoolean("$key:follow", false))
    }

    fun save(project: String?, templateId: String?, table: TableTemplateState, offset: Int, follow: Boolean) {
        if (templateId == null) return
        val key = key(project, templateId)
        prefs.edit().putString(key, fingerprint(table)).putInt("$key:step", offset)
            .putBoolean("$key:follow", follow).apply()
    }
}
