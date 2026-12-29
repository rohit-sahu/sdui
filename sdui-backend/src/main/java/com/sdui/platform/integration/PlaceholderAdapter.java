package com.sdui.platform.integration;

/** Marks an adapter that is only a stand-in (mock or local). Stage and prod refuse to start with one, unless explicitly allowed. */
public interface PlaceholderAdapter {
    String describe();
}
