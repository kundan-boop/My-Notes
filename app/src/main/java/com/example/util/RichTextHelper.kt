package com.example.util

enum class FontSizePreset(val label: String, val tag: String, val spSize: Float) {
    SMALL("Small", "small", 12f),
    NORMAL("Normal", "normal", 16f),
    MEDIUM("Medium", "medium", 18f),
    LARGE("Large", "large", 20f),
    EXTRA_LARGE("X-Large", "x-large", 24f),
    ELEPHANT("Elephant", "elephant", 32f);

    companion object {
        fun fromTag(tag: String?): FontSizePreset {
            return when (tag?.lowercase()) {
                "small", "12px", "12sp" -> SMALL
                "medium", "18px", "18sp" -> MEDIUM
                "large", "20px", "20sp" -> LARGE
                "x-large", "extra-large", "24px", "24sp" -> EXTRA_LARGE
                "elephant", "32px", "32sp" -> ELEPHANT
                else -> NORMAL
            }
        }
    }
}

enum class TextAlignmentPreset(val label: String, val tag: String) {
    LEFT("Left", "left"),
    CENTER("Center", "center"),
    RIGHT("Right", "right");

    companion object {
        fun fromTag(tag: String?): TextAlignmentPreset {
            return when (tag?.lowercase()) {
                "center" -> CENTER
                "right" -> RIGHT
                else -> LEFT
            }
        }
    }
}

data class ActiveFormats(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val highlightColor: String? = null,
    val textColor: String? = null,
    val fontSize: FontSizePreset = FontSizePreset.NORMAL,
    val alignment: TextAlignmentPreset = TextAlignmentPreset.LEFT
)
