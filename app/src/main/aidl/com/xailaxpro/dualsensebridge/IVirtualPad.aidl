package com.xailaxpro.dualsensebridge;

// Binder interface served in Shizuku's shell process.
interface IVirtualPad {
    int create(String name, int vendor, int product, int version, in byte[] descriptor) = 1;
    oneway void send(in byte[] report) = 2;
    void close() = 3;
    String diagnostics() = 4;
    // Reserved transaction used by Shizuku when it destroys the user service.
    void destroy() = 16777114;
}