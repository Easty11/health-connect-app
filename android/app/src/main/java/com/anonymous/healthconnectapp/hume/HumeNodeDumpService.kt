package com.anonymous.healthconnectapp.hume

// ─────────────────────────────────────────────────────────────────
// HumeNodeDumpService.kt
//
// READ-ONLY node-tree dump of the Hume app (health-app design 0017 U9,
// ruling R3; health-app #657). It is the field-mapping step before any
// Hume capture code exists. It never taps, scrolls, launches or navigates:
// it only writes down what the operator's own screen shows while the
// operator takes a Pod measurement and scrolls the body screens by hand.
//
// What one dump answers:
//   • Is R2's package name right? The service is scoped to HUME_PACKAGE.
//     On connect it checks that the package is installed and writes a loud
//     PACKAGE NOT INSTALLED line if not, so a wrong name fails loudly rather
//     than producing an empty file.
//   • Flutter risk: every node is written with its resource id (i=) as well
//     as its text and content-desc, so the dump shows whether values are
//     reachable by id or only by text.
//   • R5's N and M: a frame is written on every distinct settled content
//     change, stamped with wall-clock ms and ms since the session's first
//     event, so the result screen's open → mid-sync → settled sequence and
//     its timings are read off the file, not guessed.
//
// Runs in its own process (":hume", manifest) so a crash here cannot take
// the HRV scraper's process down with it (design 0017 §2b R6).
//
// Output: <external files dir>/hume_nodedump.txt, appended. Pull with
//   adb pull /sdcard/Android/data/com.anonymous.healthconnectapp/files/hume_nodedump.txt
// Each frame begins with a header line in nodedump.txt's style:
//   === <epochMs> +<msSinceSessionStart> pkg=<pkg> win=<class> frame=<n> ===
// ─────────────────────────────────────────────────────────────────

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File

class HumeNodeDumpService : AccessibilityService() {

    companion object {
        private const val TAG = "HumeNodeDump"

        // Ruling R2 (operator, 2026-12-04), from third-party listings; this
        // service is what verifies it on the device.
        const val HUME_PACKAGE = "com.elink.fittrackhealth.pro"

        // A frame is written once the tree has been quiet this long. Short on
        // purpose: R5 needs the intermediate (mid-sync) frames, not only the
        // settled one. Identical consecutive frames are not rewritten.
        private const val QUIET_MS = 400L

        // A gap this long between Hume events starts a new session block.
        private const val SESSION_GAP_MS = 120_000L

        // Bounds the file if the screen animates continuously.
        private const val MAX_FRAMES_PER_SESSION = 300

        private const val MAX_DEPTH = 60
        private const val OUT_FILE = "hume_nodedump.txt"
    }

    private val handler = Handler(Looper.getMainLooper())
    private val dumpRunnable = Runnable { dumpFrame() }

    private var sessionStartMs = 0L
    private var lastEventMs = 0L
    private var frameCount = 0
    private var lastSignature: Int? = null
    private var lastWindowClass: String = "?"

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                         AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                         AccessibilityEvent.TYPE_VIEW_SCROLLED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            notificationTimeout = 100
            packageNames = arrayOf(HUME_PACKAGE)
        }
        appendLines(listOf("##### service connected ${System.currentTimeMillis()} ${packageCheck()} #####"))
    }

    /** Installed check for R2's package: returns a one-line verdict for the dump file. */
    private fun packageCheck(): String = try {
        val info = packageManager.getPackageInfo(HUME_PACKAGE, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        "pkg=$HUME_PACKAGE installed versionName=${info.versionName} versionCode=$code"
    } catch (e: PackageManager.NameNotFoundException) {
        Log.e(TAG, "PACKAGE NOT INSTALLED: $HUME_PACKAGE — R2's package name is wrong, or Hume is not installed")
        "PACKAGE NOT INSTALLED pkg=$HUME_PACKAGE (R2 package name wrong, or Hume not installed; this service will see nothing)"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() != HUME_PACKAGE) return
        val now = System.currentTimeMillis()

        if (sessionStartMs == 0L || now - lastEventMs > SESSION_GAP_MS) {
            sessionStartMs = now
            frameCount = 0
            lastSignature = null
            appendLines(listOf("##### session start $now #####"))
        }
        lastEventMs = now

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.className?.toString()?.let { lastWindowClass = it }
        }

        handler.removeCallbacks(dumpRunnable)
        handler.postDelayed(dumpRunnable, QUIET_MS)
    }

    private fun dumpFrame() {
        if (frameCount >= MAX_FRAMES_PER_SESSION) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != HUME_PACKAGE) return

        val body = ArrayList<String>()
        walk(root, 0, body)
        val signature = body.hashCode()
        if (signature == lastSignature) return
        lastSignature = signature

        frameCount++
        val now = System.currentTimeMillis()
        val header = "=== $now +${now - sessionStartMs} pkg=$HUME_PACKAGE win=$lastWindowClass " +
                     "frame=$frameCount nodes=${body.size} ==="
        appendLines(listOf(header) + body)
        Log.d(TAG, "frame $frameCount written (${body.size} nodes, +${now - sessionStartMs} ms)")
    }

    /**
     * Writes every node that carries an id, text or content-desc, or that is
     * clickable or scrollable, indented two spaces per depth, in the field
     * order of nodedump.txt, plus click/scroll flags for the capture build.
     */
    private fun walk(node: AccessibilityNodeInfo?, depth: Int, out: MutableList<String>) {
        if (node == null || depth > MAX_DEPTH) return
        val id = node.viewIdResourceName
        val text = node.text?.toString()
        val desc = node.contentDescription?.toString()
        if (id != null || text != null || desc != null || node.isClickable || node.isScrollable) {
            val r = Rect()
            node.getBoundsInScreen(r)
            out.add(
                " ".repeat(depth * 2) +
                "i=$id text='${oneLine(text)}' desc='${oneLine(desc)}' " +
                "clk=${node.isClickable} scr=${node.isScrollable} " +
                "sel=${node.isSelected} chk=${node.isChecked} cls=${node.className} $r"
            )
        }
        for (i in 0 until node.childCount) walk(node.getChild(i), depth + 1, out)
    }

    /** Keeps one node per line; nodedump.txt let multi-line descs wrap, which is harder to parse. */
    private fun oneLine(s: String?): String = s?.replace("\n", "\\n") ?: "null"

    private fun appendLines(lines: List<String>) {
        try {
            val dir = getExternalFilesDir(null) ?: filesDir
            File(dir, OUT_FILE).appendText(lines.joinToString("\n", postfix = "\n"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write $OUT_FILE: ${e.message}")
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
