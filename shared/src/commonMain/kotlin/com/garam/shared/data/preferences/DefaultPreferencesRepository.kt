package com.garam.shared.data.preferences

import com.garam.shared.data.AppPreferences

class DefaultPreferencesRepository : PreferencesRepository {
    override fun setString(key: String, value: String) {
        AppPreferences.setString(key, value)
    }

    override fun getString(key: String, defaultValue: String?): String? {
        return AppPreferences.getString(key, defaultValue)
    }

    override fun setBoolean(key: String, value: Boolean) {
        AppPreferences.setBoolean(key, value)
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        return AppPreferences.getBoolean(key, defaultValue)
    }

    override fun clear() {
        AppPreferences.clear()
    }
}
