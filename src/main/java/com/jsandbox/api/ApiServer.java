package com.jsandbox.api;

public interface ApiServer {
    void start();
    void stop();
    int getPort();
}
