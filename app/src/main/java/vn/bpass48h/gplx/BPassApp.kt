package vn.bpass48h.gplx

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import vn.bpass48h.gplx.data.DataRepository

class BPassApp : Application() {

    lateinit var repository: DataRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = DataRepository(this)
        val nightMode = if (repository.isDarkModeEnabled()) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    companion object {
        fun repo(context: android.content.Context): DataRepository {
            return (context.applicationContext as BPassApp).repository
        }
    }
}
