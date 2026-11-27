package vg.nat.rover

import android.app.Application
import java.io.File

class RoverApplication : Application() {
    internal val config by lazy { AppConfigRepository(File(filesDir, "config.json")) }
    internal val assets by lazy { AssetStore(File(filesDir, "assets")) }
    internal val icons by lazy { IconLoader(assets) }
    internal val backgrounds by lazy { BackgroundProcessor(assets, File(cacheDir, "backgrounds")) }
}
