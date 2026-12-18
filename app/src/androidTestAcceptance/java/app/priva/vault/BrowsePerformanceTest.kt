package app.priva.vault

import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlin.system.measureNanoTime
import org.junit.Rule
import org.junit.Test

// Compare the same workload on the previous and candidate acceptance APKs.
// Write only aggregate counts and timings, never record contents or screen images.
class BrowsePerformanceTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == QA_ID)
    }

    private fun fixture(size: Int) = Vault(List(size) { i ->
        val n = (i * 7919) % size
        val title = "Sample ${n.toString().padStart(4,'0')}"
        if (i % 5 == 4) Record(type = "developer",serviceId = "render",serviceName = "Render",
            title = title,environment = "Testing",variables = listOf(Variable("TOKEN","synthetic")))
        else {
            val service = when (i % 5) {
                0 -> Catalog.all.getValue("google")
                1 -> Catalog.all.getValue("bpi")
                else -> Catalog.custom(title)
            }
            Record(serviceId = service.id,serviceName = service.name,title = title,
                identifier = "sample$n@example.test",password = "synthetic",favorite = i % 13 == 0)
        }
    })

    @Test fun browse() {
        val csv = StringBuilder("size,trial,cold_ns,cycle_ns,search_ns,allocated_bytes,used_heap_bytes\n")
        val filters = listOf(VaultFilter.Accounts,VaultFilter.Banking,VaultFilter.Favorites,
            VaultFilter.Secrets,VaultFilter.All)
        val runtime = Runtime.getRuntime()
        fun allocated() = Debug.getRuntimeStat("art.gc.bytes-allocated").toLong()
        for (size in listOf(100,500,1000,2000)) {
            val vault = fixture(size)
            vault.validate()
            val index = vault.indexes()
            fun matches(r: Record,q: String) = q in index.getValue(r.id)
            repeat(25) { trial ->
                lateinit var groups: AccountGroups
                val cold = measureNanoTime {
                    groups = AccountGroups(vault.records)
                    check(!groups.organize(VaultFilter.All,true,"",::matches).empty)
                }
                fun cycle() {
                    for (filter in filters) check(!groups.organize(filter,true,"",::matches).empty)
                }
                cycle()
                val before = allocated()
                val browse = measureNanoTime { cycle() }
                val search = measureNanoTime {
                    for (term in listOf("s","sam","sample 0","sample 00"))
                        check(!groups.organize(VaultFilter.All,true,term,::matches).empty)
                }
                val bytes = allocated() - before
                if (trial >= 5) csv.appendLine("$size,$trial,$cold,$browse,$search,$bytes,${runtime.totalMemory()-runtime.freeMemory()}")
            }
        }
        File(context.cacheDir,"browse.csv").writeText(csv.toString())
    }

    @Test fun glassFrames() {
        val session = ViewModelProvider(rule.activity)[Session::class.java]
        val state = Ui(true,Appearance("Light"),vault = fixture(1000))
        val csv = StringBuilder("total_ns,draw_ns,dropped_reports\n")
        val listener = Window.OnFrameMetricsAvailableListener { _,frame,dropped ->
            csv.append(frame.getMetric(FrameMetrics.TOTAL_DURATION)).append(',')
                .append(frame.getMetric(FrameMetrics.DRAW_DURATION)).append(',')
                .appendLine(dropped)
        }
        rule.runOnUiThread {
            check(rule.activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0)
            rule.activity.setContent {
                CompositionLocalProvider(LocalSession provides session,LocalUi provides state) {
                    PrivaTheme(state.appearance) { Surface(Modifier.fillMaxSize()) { Root() } }
                }
            }
        }
        fun tab(name: String) = rule.onNode(hasText(name) and isSelectable()).performClick()
        fun navigate() {
            tab("Accounts")
            rule.onNode(hasContentDescription("Developer secrets") and isSelectable()).performClick()
            val list = rule.onNode(hasScrollToIndexAction())
            list.performScrollToIndex(0)
            list.performTouchInput { swipeUp() }
            tab("All")
            rule.onNodeWithContentDescription("Settings").performClick()
            rule.onNodeWithContentDescription("Back").performClick()
            rule.waitForIdle()
        }
        navigate()
        val thread = HandlerThread("QA frames").apply { start() }
        rule.runOnIdle { rule.activity.window.addOnFrameMetricsAvailableListener(listener,Handler(thread.looper)) }
        try { repeat(4) { navigate() } } finally {
            rule.runOnIdle { rule.activity.window.removeOnFrameMetricsAvailableListener(listener) }
            thread.quitSafely()
            thread.join()
        }
        val output = csv.toString()
        check(output.count { it == '\n' } > 20)
        File(context.cacheDir,"frames.csv").writeText(output)
    }
}
