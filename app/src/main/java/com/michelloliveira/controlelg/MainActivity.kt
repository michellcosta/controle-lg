package com.michelloliveira.controlelg

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import coil.Coil
import coil.ImageLoader
import com.michelloliveira.controlelg.tv.TvNetwork
import com.michelloliveira.controlelg.ui.AppRoot
import com.michelloliveira.controlelg.ui.theme.ControleLGTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // barra de navegação/status na identidade do app: transparentes e
        // sem o contraste claro que o Android 15 força na navegação de 3 botões
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.navigationBarColor = Color.TRANSPARENT
        window.statusBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }

        // ícones dos apps vêm de https://IP:3001 com certificado self-signed
        // da TV: o Coil precisa usar o mesmo cliente que confia nele
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(TvNetwork.client)
                .crossfade(true)
                .build()
        )

        // Atalho "Digitar na TV" (segurar o ícone do app)
        if (intent?.action == ACTION_OPEN_KEYBOARD) {
            vm.openKeyboardSheet()
        }

        setContent {
            ControleLGTheme {
                AppRoot(vm)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_OPEN_KEYBOARD) {
            vm.openKeyboardSheet()
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onAppResume()
    }

    /** Com o app aberto no controle, os botões físicos de volume controlam a TV */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (!vm.keyboardSheet.value && !vm.numberSheet.value && !vm.showYouTube.value) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    vm.volumeUp()
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    vm.volumeDown()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val ACTION_OPEN_KEYBOARD = "com.michelloliveira.controlelg.action.OPEN_KEYBOARD"
    }
}
