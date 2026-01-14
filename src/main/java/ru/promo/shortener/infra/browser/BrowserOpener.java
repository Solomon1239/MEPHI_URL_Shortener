package ru.promo.shortener.infra.browser;

import java.io.IOException;

public interface BrowserOpener {
    void open(String url) throws IOException;
}
