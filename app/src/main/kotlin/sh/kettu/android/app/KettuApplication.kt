package sh.kettu.android.app

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.itos.coui.material3.CouiMaterial3Style
import com.itos.coui.theme.Coui
import sh.kettu.android.system.Traces

/** Kettu Android application entry point: initializes COUI-Kit M3 style bridging and global [AppModel]. */
class KettuApplication : Application() {
    lateinit var appModel: AppModel
        private set

    override fun onCreate() {
        super.onCreate()
        Coui.initialize(defaultStyle = CouiMaterial3Style())
        appModel = Traces.section(Traces.START_APP) { AppModel(applicationContext) }
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    appModel.onEnterForeground()
                }

                override fun onStop(owner: LifecycleOwner) {
                    appModel.onEnterBackground()
                }
            },
        )
    }
}
