package one.zerosixteen.stackconnect.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import one.zerosixteen.stackconnect.core.designsystem.theme.StackTheme
import one.zerosixteen.stackconnect.feature.gallery.ComponentGallery

/** The component gallery, an icon of its own in debug builds. `--es sample Rows` opens one, `--ez dynamicColor true`. */
class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val sample = intent.getStringExtra("sample")
        val dynamicColor = intent.getBooleanExtra("dynamicColor", false)
        setContent { StackTheme(dynamicColor = dynamicColor) { ComponentGallery(sample) } }
    }
}
