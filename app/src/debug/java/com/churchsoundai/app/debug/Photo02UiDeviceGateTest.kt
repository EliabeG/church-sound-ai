package com.churchsoundai.app.debug

import android.app.UiAutomation
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Same-APK end-to-end accessibility proof. It launches through shell identity because MIUI blocks
 * ActivityScenario background starts, then interacts with the actual production MainActivity.
 */
class Photo02UiDeviceGateTest {
    private lateinit var automation: UiAutomation

    @Before
    fun setUp() {
        automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        launchFreshMainActivity()
    }

    @After
    fun tearDown() {
        shell("input keyevent KEYCODE_HOME")
    }

    @Test
    fun paDetailMatchesReferenceAndRealEditFormIsReachable() {
        click("Abrir detalhes de PA Principal")
        assertNotNull(waitFor("Oneal OPB-1660 (Ativa + Passiva)"))
        assertNotNull(waitFor("Tipo: Caixa Ativa + Passiva 12\""))
        assertNotNull(waitFor("Resposta de Frequência: 60 Hz – 18 kHz"))

        repeat(3) { swipeUp() }
        click("Editar dados de PA Principal")
        assertNotNull(waitFor("Escolher imagem"))
        assertNotNull(waitFor("Categoria: PA principal"))

        repeat(7) { swipeUp() }
        assertNotNull(waitFor("Salvar Alterações"))
    }

    @Test
    fun destructiveCategoryChangeRequiresConfirmationAndCancelKeepsPa() {
        click("Abrir detalhes de PA Principal")
        repeat(3) { swipeUp() }
        click("Editar dados de PA Principal")
        click("Categoria: PA principal")
        click("Mesa de som")

        assertNotNull(waitFor("Alterar categoria?"))
        assertNotNull(waitFor("Resposta de frequência"))
        click("Manter categoria")
        assertNotNull(waitFor("Categoria: PA principal"))
    }

    private fun launchFreshMainActivity() {
        shell(
            "am start -W -n com.churchsoundai.app/.MainActivity " +
                "-f 0x10008000",
        )
        assertNotNull(waitFor("Church Sound AI", timeoutMillis = 15_000L))
    }

    private fun click(query: String) {
        val target = waitForClickable(query)
        assertNotNull("Missing clickable node containing: $query", target)
        requireNotNull(target).performAction(AccessibilityNodeInfo.ACTION_CLICK)
        SystemClock.sleep(350)
    }

    private fun waitForClickable(query: String, timeoutMillis: Long = 10_000L): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMillis
        while (SystemClock.uptimeMillis() < deadline) {
            findClickable(automation.rootInActiveWindow, query)?.let { return it }
            SystemClock.sleep(100)
        }
        return null
    }

    private fun waitFor(query: String, timeoutMillis: Long = 10_000L): AccessibilityNodeInfo? {
        val deadline = SystemClock.uptimeMillis() + timeoutMillis
        while (SystemClock.uptimeMillis() < deadline) {
            find(automation.rootInActiveWindow, query)?.let { return it }
            SystemClock.sleep(100)
        }
        return null
    }

    private fun find(root: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.text?.toString()?.contains(query, ignoreCase = true) == true ||
                node.contentDescription?.toString()?.contains(query, ignoreCase = true) == true
            ) return node
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::add)
        }
        return null
    }

    private fun findClickable(root: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var exactText: AccessibilityNodeInfo? = null
        var fallback: AccessibilityNodeInfo? = null
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val description = node.contentDescription?.toString()
            val text = node.text?.toString()
            val clickable = node.clickableAncestor()
            if (description.equals(query, ignoreCase = true) && clickable != null) return clickable
            if (exactText == null && text.equals(query, ignoreCase = true)) exactText = clickable
            if (fallback == null && clickable != null &&
                (description?.contains(query, ignoreCase = true) == true || text?.contains(query, ignoreCase = true) == true)
            ) fallback = clickable
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::add)
        }
        return exactText ?: fallback
    }

    private fun AccessibilityNodeInfo.clickableAncestor(): AccessibilityNodeInfo? {
        var candidate: AccessibilityNodeInfo? = this
        while (candidate != null && !candidate.isClickable) candidate = candidate.parent
        return candidate
    }

    private fun swipeUp() {
        shell("input swipe 540 1900 540 650 300")
        SystemClock.sleep(220)
    }

    private fun shell(command: String) {
        val descriptor: ParcelFileDescriptor = automation.executeShellCommand(command)
        descriptor.close()
        SystemClock.sleep(300)
    }
}
