package com.xailaxpro.dualsensebridge;

// Binder interface served in Shizuku's shell process.
interface IVirtualPad {
    // Reserved transaction used by Shizuku when it destroys the user service.
    void destroy() = 16777114;
    int create(String name, int vendor, int product, int version, in byte[] descriptor);
    oneway void send(in byte[] report);
    void close();
    String diagnostics();
}