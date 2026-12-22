package one.zerosixteen.stackconnect.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import org.koin.android.ext.android.get
import org.koin.android.ext.android.getKoin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Before anything reads data.
        readLaunchOptions(intent, getKoin())
        get<AppStartup>().start()
        setContent {
            // Placeholder: the theme, the navigation and the screens come with the design system.
            Surface(Modifier.fillMaxSize()) {}
        }
    }
}
