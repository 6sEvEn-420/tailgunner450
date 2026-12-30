package com.tailgunner450.app;

// Runs inside the TailGunner app process, implemented by MapsLayersAccessibilityService. The
// Shizuku helper calls it over Binder only for Google Maps' browse-screen Layers toggles.
interface IMapsLayersAutomation {
    // Switch on Traffic and Raised buildings if needed, confirm both, close the Layers menu and
    // return a short status: "ok:<message>", "error: <reason>", "not browsing", "cancelled",
    // "unavailable" or "busy". It never leaves the menu open and stops by timeoutMs.
    String runLayers(long timeoutMs) = 1;

    // Ask an in-flight runLayers() to stop after closing any Layers menu it opened.
    void cancelLayers() = 2;
}
