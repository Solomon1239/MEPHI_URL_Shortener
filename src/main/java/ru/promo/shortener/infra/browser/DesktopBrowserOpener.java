package ru.promo.shortener.infra.browser;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

public final class DesktopBrowserOpener implements BrowserOpener {

    @Override
    public void open(String url) throws IOException {
        if (!Desktop.isDesktopSupported()) {
            throw new IOException("Desktop API is not supported on this system");
        }
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (Exception e) {
            throw new IOException("Failed to open browser for url: " + url, e);
        }
    }
}
