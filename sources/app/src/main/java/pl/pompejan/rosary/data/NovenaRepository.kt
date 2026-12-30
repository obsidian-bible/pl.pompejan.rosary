package pl.pompejan.rosary.data

import android.annotation.SuppressLint
import android.content.Context

/** SharedPreferences-backed storage of one small versioned JSON document. */
class NovenaRepository(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): NovenaState {
        val raw = preferences.getString(KEY_STATE, null)
        return StateJson.fromJson(raw)
    }

    @SuppressLint("ApplySharedPref")
    fun save(state: NovenaState) {
        preferences.edit().putString(KEY_STATE, StateJson.toJson(state)).commit()
    }

    companion object {
        private const val PREFS_NAME = "novena"
        private const val KEY_STATE = "novena_state_v1"
    }
}
