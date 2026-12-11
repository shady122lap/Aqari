package com.aqari.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.aqari.app.security.SessionManager
import com.aqari.app.ui.AqariRoot
import com.aqari.app.ui.theme.AqariTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // منع لقطات الشاشة وإخفاء المحتوى في قائمة التطبيقات الأخيرة
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        lifecycleScope.launch {
            while (isActive) {
                delay(5_000)
                session.checkIdle()
            }
        }
        setContent {
            AqariTheme { AqariRoot() }
        }
    }

    override fun onStart() {
        super.onStart()
        session.onForegrounded()
    }

    override fun onStop() {
        super.onStop()
        session.onBackgrounded()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        session.touch()
    }
}
