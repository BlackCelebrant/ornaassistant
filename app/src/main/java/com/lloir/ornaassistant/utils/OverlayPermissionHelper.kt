package com.lloir.ornaassistant.utils

import android.content.Context

object PermissionHelper {
    // TYPE_ACCESSIBILITY_OVERLAY is provided by the enabled accessibility service.
    fun hasOverlayPermission(context: Context): Boolean = isAccessibilityServiceEnabled(context)
    fun isAccessibilityServiceEnabled(context: Context): Boolean =
        AccessibilityUtils.isAccessibilityServiceEnabled(context)
    fun hasAllPermissions(context: Context): Boolean = isAccessibilityServiceEnabled(context)
}
fun Context.hasOverlayPermission(): Boolean = PermissionHelper.hasOverlayPermission(this)
fun Context.hasAccessibilityPermission(): Boolean = PermissionHelper.isAccessibilityServiceEnabled(this)
fun Context.hasAllRequiredPermissions(): Boolean = PermissionHelper.hasAllPermissions(this)
