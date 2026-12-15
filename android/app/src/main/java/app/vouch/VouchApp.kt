package app.vouch

import android.app.Application
import app.vouch.data.DemoStore
import app.vouch.feature.mentor.MentorEngine

class VouchApp : Application() {
    val store: DemoStore by lazy { DemoStore() }
    val mentor: MentorEngine by lazy { MentorEngine(this) }
}
