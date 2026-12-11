package com.google.wear.input;

import android.view.HapticFeedbackConstants;

/**
 * 国行 Wear OS 设备（如澎湃 OS 4）缺失 Google Wear OS SDK {@code WearHapticFeedbackConstants} 时的兼容层。
 * 按最新 Wear OS SDK 标准提供静态方法，并映射到 Android 14+ ({@code minSdk = 34}) 原生触控反馈常量。
 */
public final class WearHapticFeedbackConstants {

    private WearHapticFeedbackConstants() {
    }

    public static int getScrollTick() {
        return HapticFeedbackConstants.CLOCK_TICK;
    }

    public static int getScrollItemFocus() {
        return HapticFeedbackConstants.SEGMENT_TICK;
    }

    public static int getScrollLimit() {
        return HapticFeedbackConstants.GESTURE_END;
    }
}
