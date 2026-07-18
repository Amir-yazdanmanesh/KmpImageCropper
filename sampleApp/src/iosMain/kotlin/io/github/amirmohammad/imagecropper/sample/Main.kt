package io.github.amirmohammad.imagecropper.sample

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

public fun MainViewController(): UIViewController = ComposeUIViewController {
    SampleApp()
}
