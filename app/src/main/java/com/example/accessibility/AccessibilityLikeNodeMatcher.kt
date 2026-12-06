package com.example.accessibility

import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.AppContextCategory
import java.util.ArrayDeque

/**
 * Lightweight immutable snapshot of an AccessibilityNodeInfo used for pure, testable matching.
 */
data class AccessibilityNodeSnapshot(
    val viewIdResourceName: String?,
    val contentDescription: String?,
    val text: String?,
    val isClickable: Boolean,
    val isCheckable: Boolean,
    val isChecked: Boolean,
    val isSelected: Boolean,
    val isEnabled: Boolean
)

enum class NodeLikeMatchResult {
    CLICKABLE_LIKE,
    ALREADY_LIKED,
    NOT_A_MATCH
}

sealed interface NodeSearchOutcome {
    data class ClickTarget(val node: AccessibilityNodeInfo) : NodeSearchOutcome
    data object AlreadyLiked : NodeSearchOutcome
    data object NotFound : NodeSearchOutcome
}

/**
 * Pure matcher + bounded AccessibilityNodeInfo tree search for identifying Like buttons
 * across Instagram Reels, TikTok, YouTube Shorts, and general apps without false positives.
 */
object AccessibilityLikeNodeMatcher {

    private const val MAX_NODES_VISITED = 220

    private val INSTAGRAM_LIKE_IDS = listOf(
        "row_feed_button_like",
        "clips_like_button",
        "like_button"
    )

    private val TIKTOK_LIKE_IDS = listOf(
        "digg",
        "like_button",
        "like_icon"
    )

    private val YOUTUBE_LIKE_IDS = listOf(
        "reel_like_button",
        "like_button",
        "like_icon"
    )

    private val NEGATIVE_KEYWORDS = listOf(
        "dislike",
        "comment",
        "share",
        "repost",
        "bookmark",
        "save",
        "follow",
        "subscribe",
        "أعجبهم",
        "تعليق",
        "مشاركة",
        "حفظ",
        "لم يعجبني"
    )

    private val ALREADY_LIKED_KEYWORDS = listOf(
        "unlike",
        "remove like",
        "liked",
        "إلغاء الإعجاب",
        "تم الإعجاب"
    )

    private val LIKE_DESCRIPTION_KEYWORDS = listOf(
        "like this video",
        "like video",
        "like",
        "إعجاب",
        "أعجبني"
    )

    fun evaluateSnapshot(
        snapshot: AccessibilityNodeSnapshot,
        category: AppContextCategory
    ): NodeLikeMatchResult {
        if (!snapshot.isEnabled) return NodeLikeMatchResult.NOT_A_MATCH

        val viewId = snapshot.viewIdResourceName?.lowercase().orEmpty()
        val desc = snapshot.contentDescription?.lowercase().orEmpty()
        val text = snapshot.text?.lowercase().orEmpty()
        val combinedLabel = "$desc $text".trim()

        if (NEGATIVE_KEYWORDS.any { combinedLabel.contains(it) || viewId.contains(it) }) {
            return NodeLikeMatchResult.NOT_A_MATCH
        }

        val idMatched = when (category) {
            AppContextCategory.INSTAGRAM -> INSTAGRAM_LIKE_IDS.any { viewId.contains(it) }
            AppContextCategory.TIKTOK -> TIKTOK_LIKE_IDS.any { viewId.contains(it) }
            AppContextCategory.YOUTUBE -> YOUTUBE_LIKE_IDS.any { viewId.contains(it) }
            AppContextCategory.OTHER -> viewId.contains("like_button") || viewId.contains("btn_like")
        }

        val labelMatched = LIKE_DESCRIPTION_KEYWORDS.any { keyword ->
            combinedLabel == keyword ||
                combinedLabel.startsWith("$keyword ") ||
                combinedLabel.contains(" $keyword") ||
                combinedLabel.contains(keyword)
        }

        if (!idMatched && !labelMatched) {
            return NodeLikeMatchResult.NOT_A_MATCH
        }

        // Guard against double-liking / toggling off an already liked post
        val explicitlyUnlikes = ALREADY_LIKED_KEYWORDS.any { keyword ->
            combinedLabel == keyword || combinedLabel.startsWith("$keyword ") || combinedLabel.contains(keyword)
        }
        if (snapshot.isSelected || (snapshot.isCheckable && snapshot.isChecked) || explicitlyUnlikes) {
            return NodeLikeMatchResult.ALREADY_LIKED
        }

        return NodeLikeMatchResult.CLICKABLE_LIKE
    }

    fun findLikeTarget(
        root: AccessibilityNodeInfo?,
        category: AppContextCategory
    ): NodeSearchOutcome {
        if (root == null) return NodeSearchOutcome.NotFound

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        var sawAlreadyLiked = false

        while (queue.isNotEmpty() && visited < MAX_NODES_VISITED) {
            val current = queue.removeFirst()
            visited++

            val snapshot = AccessibilityNodeSnapshot(
                viewIdResourceName = current.viewIdResourceName,
                contentDescription = current.contentDescription?.toString(),
                text = current.text?.toString(),
                isClickable = current.isClickable,
                isCheckable = current.isCheckable,
                isChecked = current.isChecked,
                isSelected = current.isSelected,
                isEnabled = current.isEnabled
            )

            when (evaluateSnapshot(snapshot, category)) {
                NodeLikeMatchResult.ALREADY_LIKED -> {
                    sawAlreadyLiked = true
                }
                NodeLikeMatchResult.CLICKABLE_LIKE -> {
                    val clickableNode = findClickableNodeOrAncestor(current)
                    if (clickableNode != null) {
                        drainUnusedNodes(queue, root, except = clickableNode)
                        return NodeSearchOutcome.ClickTarget(clickableNode)
                    }
                }
                NodeLikeMatchResult.NOT_A_MATCH -> Unit
            }

            val childCount = current.childCount
            for (i in 0 until childCount) {
                val child = current.getChild(i)
                if (child != null) {
                    queue.addLast(child)
                }
            }

            if (current !== root) {
                safeRecycle(current)
            }
        }

        drainUnusedNodes(queue, root, except = null)
        return if (sawAlreadyLiked) NodeSearchOutcome.AlreadyLiked else NodeSearchOutcome.NotFound
    }

    private fun findClickableNodeOrAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isClickable) return node
        var parent: AccessibilityNodeInfo? = node.parent
        var depth = 0
        while (parent != null && depth < 3) {
            if (parent.isClickable) {
                return parent
            }
            val next = parent.parent
            safeRecycle(parent)
            parent = next
            depth++
        }
        if (parent != null) safeRecycle(parent)
        return null
    }

    private fun drainUnusedNodes(
        queue: ArrayDeque<AccessibilityNodeInfo>,
        root: AccessibilityNodeInfo,
        except: AccessibilityNodeInfo?
    ) {
        while (queue.isNotEmpty()) {
            val item = queue.removeFirst()
            if (item !== root && item !== except) {
                safeRecycle(item)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun safeRecycle(node: AccessibilityNodeInfo?) {
        try {
            node?.recycle()
        } catch (_: Throwable) {
        }
    }
}
