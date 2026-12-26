package dev.minigames.panel;

/** A way to make the server reachable from the internet. */
interface Link {
    void start();
    void stop();
    boolean running();
    boolean connected();
    /** Public address, or null until there is one. */
    String host();
}
