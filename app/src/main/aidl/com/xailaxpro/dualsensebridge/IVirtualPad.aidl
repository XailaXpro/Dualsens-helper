package com.xailaxpro.dualsensebridge;

// Binder interface served in Shizuku's shell process.
interface IVirtualPad {
    int create(String name, int vendor, int product, int version, in byte[] descriptor);
    oneway void send(in byte[] report);
    void close();
    String diagnostics();
}