package vg.nat.rover

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class InsetsPolicyTest {
    @Test fun homeReceivesKeyboardInsetsWithoutLayingOutAgainstTheAnimatedInset() {
        val manifest = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val activities = manifest.getElementsByTagName("activity")
        val home = (0 until activities.length).map { activities.item(it) as org.w3c.dom.Element }
            .first { it.getAttributeNS("http://schemas.android.com/apk/res/android", "name") == ".HomeActivity" }
        assertEquals("adjustResize", home.getAttributeNS("http://schemas.android.com/apk/res/android", "windowSoftInputMode"))
        val source = File("src/main/java/vg/nat/rover/HomeActivity.kt").readText()
        assertFalse(source.contains("WindowInsets.safeDrawing"))
    }
}
