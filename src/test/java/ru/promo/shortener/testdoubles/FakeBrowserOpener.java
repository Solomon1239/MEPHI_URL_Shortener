package ru.promo.shortener.testdoubles;

import ru.promo.shortener.infra.browser.BrowserOpener;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class FakeBrowserOpener implements BrowserOpener {
    private final List<String> opened = new ArrayList<>();
    private boolean fail;

    public void setFail(boolean fail) {
        this.fail = fail;
    }

    @Override
    public void open(String url) throws IOException {
        if (fail) throw new IOException("boom");
        opened.add(url);
    }

    public List<String> openedUrls() {
        return List.copyOf(opened);
    }
}
