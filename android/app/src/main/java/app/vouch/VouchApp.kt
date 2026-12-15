package app.vouch

import android.app.Application
import app.vouch.data.DemoStore

class VouchApp : Application() {
    val store: DemoStore by lazy { DemoStore() }
}
