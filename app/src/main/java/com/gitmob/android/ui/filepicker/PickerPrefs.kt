package com.gitmob.android.ui.filepicker

import android.content.Context

/**
 * 文件选择器的默认排序偏好。
 *
 * 用户在排序面板勾选“设为默认排序”后，之后打开任何选择器都会沿用该排序。
 */
object PickerPrefs {

    private const val PREFS = "gitmob_picker_prefs"
    private const val KEY_SORT_TYPE = "sort_type"
    private const val KEY_SORT_ORDER = "sort_order"

    fun sortTypeOrNull(context: Context): Int? {
        val value = prefs(context).getInt(KEY_SORT_TYPE, -1)
        return if (value in SortType.entries.indices) value else null
    }

    fun sortOrderOrNull(context: Context): Int {
        val value = prefs(context).getInt(KEY_SORT_ORDER, SortOrder.ASCENDING.ordinal)
        return if (value in SortOrder.entries.indices) value else SortOrder.ASCENDING.ordinal
    }

    fun hasDefault(context: Context): Boolean = sortTypeOrNull(context) != null

    fun save(context: Context, type: SortType, order: SortOrder) {
        prefs(context).edit()
            .putInt(KEY_SORT_TYPE, type.ordinal)
            .putInt(KEY_SORT_ORDER, order.ordinal)
            .apply()
    }

    fun clear(context: Context) {
        prefs(context).edit()
            .remove(KEY_SORT_TYPE)
            .remove(KEY_SORT_ORDER)
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
