package io.github.ycerdari.narra.shell;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class WindowCaptionTest {
    @Test void windowsUsesNativeTitleBarUnlessJavaFxPreviewIsEnabled() {
        var properties = new Properties();
        properties.setProperty("os.name", "Windows 11");
        assertFalse(ShellController.wantsExtendedCaption(properties));
        properties.setProperty("javafx.enablePreview", "false");
        assertFalse(ShellController.wantsExtendedCaption(properties));
        properties.setProperty("javafx.enablePreview", "true");
        assertTrue(ShellController.wantsExtendedCaption(properties));
        properties.setProperty("narra.nativeTitleBar", "true");
        assertFalse(ShellController.wantsExtendedCaption(properties));
    }

    @Test void previewDoesNotChangeTheTitleBarOnOtherPlatforms() {
        var properties = new Properties();
        properties.setProperty("os.name", "Linux");
        properties.setProperty("javafx.enablePreview", "true");
        assertFalse(ShellController.wantsExtendedCaption(properties));
    }
}
