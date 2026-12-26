// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import helium314.keyboard.latin.App
import kotlinx.coroutines.Dispatchers

/** Finish startup before Robolectric can dispose of the application sandbox. */
class TestApp : App() {
    override val startupDispatcher get() = Dispatchers.Unconfined
}
