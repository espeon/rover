package vg.nat.rover

import android.app.Application
import java.io.File

class RoverApplication : Application() {
    internal val config by lazy { AppConfigRepository(File(filesDir, "config.json")) }
}
