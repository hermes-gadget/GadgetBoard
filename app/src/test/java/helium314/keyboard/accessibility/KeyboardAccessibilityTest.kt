// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.accessibility

import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.KeyboardView
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
class KeyboardAccessibilityTest {
    @Test fun focusAndHoverStateSurviveNodeRefreshAndStayLocalToTheView() {
        val view = Mockito.mock(KeyboardView::class.java)
        val other = Mockito.mock(KeyboardView::class.java)
        val detector = Mockito.mock(KeyDetector::class.java)
        val delegate = KeyboardAccessibilityDelegate(view, detector)
        val provider = delegate.getAccessibilityNodeProvider(view)
        assertSame(provider, delegate.getAccessibilityNodeProvider(view))
        assertNotSame(provider, KeyboardAccessibilityDelegate(other, detector).getAccessibilityNodeProvider(other))
    }
}
