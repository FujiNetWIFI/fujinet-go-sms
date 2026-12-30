package online.fujinet.go.sms

import android.app.Application

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
    }
}
