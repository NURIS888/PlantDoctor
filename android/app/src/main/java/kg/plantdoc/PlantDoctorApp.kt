package kg.plantdoc

import android.app.Application
import kg.plantdoc.work.ReportWorker

class PlantDoctorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReportWorker.schedule(this)   // send any reports left from earlier offline use
    }
}
