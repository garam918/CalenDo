package com.garam.shared.data

expect object AppPreferences {
    fun setString(key: String, value: String)
    fun getString(key: String, defaultValue: String? = null): String?
    fun setBoolean(key: String, value: Boolean)
    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean
    /** 저장된 `false` 와 키 없음을 구분하기 위한 존재 확인. */
    fun contains(key: String): Boolean
    fun clear()
}