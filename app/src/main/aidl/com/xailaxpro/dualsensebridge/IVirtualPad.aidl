package com.xailaxpro.dualsensebridge;

interface IVirtualPad {
    int create(String name, int vendor, int product, int version, in byte[] descriptor) = 1;
    oneway void send(in byte[] report) = 2;
    void close() = 3;
    String diagnostics() = 4;
    boolean startInput() = 5;
    void stopInput() = 6;
    String inputStatus() = 7;
    void destroy() = 16777114;
}