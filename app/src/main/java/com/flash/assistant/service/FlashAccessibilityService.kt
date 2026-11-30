package com.flash.assistant.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Accessibility Service for Flash AI.
 * Enables hands-free voice control for navigating Back, Home, Recent Apps,
 * reading visible screen content, clicking buttons, typing, and scrolling.
 */
class FlashAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "FlashAccessService"

        private var instance: FlashAccessibilityService? = null

        private val _isServiceActive = MutableStateFlow(false)
        val isServiceActive: StateFlow<Boolean> = _isServiceActive.asStateFlow()

        fun getInstance(): FlashAccessibilityService? = instance

        fun isConnected(): Boolean = _isServiceActive.value
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceActive.value = true
        Log.i(TAG, "FlashAccessibilityService connected successfully")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Active event monitoring if needed for screen changes
    }

    override fun onInterrupt() {
        Log.w(TAG, "FlashAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance == this) {
            instance = null
            _isServiceActive.value = false
        }
    }

    /**
     * Navigates back via system global action.
     */
    fun performBack(): Boolean {
        return performGlobalAction(GLOBAL_ACTION_BACK)
    }

    /**
     * Navigates home via system global action.
     */
    fun performHome(): Boolean {
        return performGlobalAction(GLOBAL_ACTION_HOME)
    }

    /**
     * Opens recent apps overview via system global action.
     */
    fun performRecents(): Boolean {
        return performGlobalAction(GLOBAL_ACTION_RECENTS)
    }

    /**
     * Reads all visible text and interactive labels from the current active window.
     */
    fun readVisibleContent(): String {
        val rootNode = rootInActiveWindow ?: return "No active window content could be read. Ensure app is in foreground."
        val builder = StringBuilder()
        val visited = mutableSetOf<String>()

        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null) return

            val text = node.text?.toString()?.trim()
            val desc = node.contentDescription?.toString()?.trim()
            val label = when {
                !text.isNullOrEmpty() && !desc.isNullOrEmpty() && text != desc -> "$text ($desc)"
                !text.isNullOrEmpty() -> text
                !desc.isNullOrEmpty() -> desc
                else -> null
            }

            if (label != null && visited.add(label)) {
                if (node.isClickable) {
                    builder.append("• [Button/Interactive] $label\n")
                } else if (node.isEditable) {
                    builder.append("• [Input Field] $label\n")
                } else {
                    builder.append("• $label\n")
                }
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i))
            }
        }

        traverse(rootNode)
        return if (builder.isEmpty()) {
            "Screen is active, but contains no accessible text labels."
        } else {
            "Visible Screen Content:\n${builder.toString().trim()}"
        }
    }

    /**
     * Searches for a button or text on screen matching query and clicks it.
     */
    fun clickElementByText(query: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        val matches = rootNode.findAccessibilityNodeInfosByText(query)
        if (matches.isNullOrEmpty()) return false

        for (node in matches) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.isClickable) {
                    val clicked = target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    if (clicked) return true
                }
                target = target.parent
            }
        }
        return false
    }

    /**
     * Types text into the currently focused editable field.
     */
    fun typeTextIntoFocused(text: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        val focused = rootNode.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: rootNode.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)

        if (focused != null && focused.isEditable) {
            val args = Bundle()
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
            return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
        return false
    }

    /**
     * Scrolls the nearest scrollable list up or down.
     */
    fun scroll(scrollDown: Boolean): Boolean {
        val rootNode = rootInActiveWindow ?: return false

        fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
            if (node == null) return null
            if (node.isScrollable) return node
            for (i in 0 until node.childCount) {
                val found = findScrollable(node.getChild(i))
                if (found != null) return found
            }
            return null
        }

        val scrollable = findScrollable(rootNode)
        return if (scrollable != null) {
            val action = if (scrollDown) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            scrollable.performAction(action)
        } else {
            // Fallback gesture dispatch
            dispatchScrollGesture(scrollDown)
        }
    }

    private fun dispatchScrollGesture(scrollDown: Boolean): Boolean {
        val displayMetrics = resources.displayMetrics
        val width = displayMetrics.widthPixels.toFloat()
        val height = displayMetrics.heightPixels.toFloat()

        val startX = width / 2f
        val startY = if (scrollDown) height * 0.75f else height * 0.25f
        val endY = if (scrollDown) height * 0.25f else height * 0.75f

        val path = Path()
        path.moveTo(startX, startY)
        path.lineTo(startX, endY)

        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 300))
            .build()

        return dispatchGesture(gesture, null, null)
    }
}
