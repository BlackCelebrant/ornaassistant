package com.lloir.ornaassistant.utils

/** Never emit screen-derived messages or exception details to logcat, even in debug builds. */
@Suppress("UNUSED_PARAMETER")
object PrivateLog {
    fun v(tag: String, message: String, error: Throwable? = null): Int = 0
    fun d(tag: String, message: String, error: Throwable? = null): Int = 0
    fun i(tag: String, message: String, error: Throwable? = null): Int = 0
    fun w(tag: String, message: String, error: Throwable? = null): Int = 0
    fun e(tag: String, message: String, error: Throwable? = null): Int = 0
}
