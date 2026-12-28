# DualSense Bridge

Android companion app for the PlayStation DualSense and Geometry Dash.

## Current implementation status

- DualSense detection and Android key-event monitor.
- Button capture preference for future mapping.
- Shizuku integration and a privileged user service.
- A /dev/uhid transport that creates a generic virtual HID gamepad.
- A 12-byte HID report encoder for four axes, two triggers and sixteen held buttons.
- In-app controls to request Shizuku access, create the virtual device, stop it and inspect diagnostics.

**Not finished yet:** the physical DualSense event reader is not connected to the virtual HID output. The app does not yet grab the physical evdev node, prevent duplicate physical input, or forward real button/axis state to the virtual device. Therefore this branch is a virtual-HID foundation, not a finished Geometry Dash controller.

## Setup for the current development build

1. Install and activate Shizuku using Android Wireless debugging (or another supported activation method).
2. Open DualSense Bridge and grant its Shizuku permission.
3. Tap Create HID. Android should register a separate virtual gamepad if the device firmware permits access to /dev/uhid.
4. Check the diagnostics text. Stop the virtual device before leaving the app.

The app currently uses a generic HID identity (VID 0x1209 / PID 0x5042). It has not yet been verified against Geometry Dash.

## Next engineering stage

1. Discover the DualSense event node by its USB/Bluetooth vendor and product identifiers.
2. Read EV_KEY and EV_ABS events from the physical controller under Shizuku.
3. Safely grab/release the event node and handle disconnects without leaving stuck buttons.
4. Map physical button DOWN/UP states and analog axes/triggers into HID reports.
5. Add editable mappings, dead-zone calibration, and live input diagnostics.

Research references:
- https://github.com/Foxnet-Lab/GhostPad — virtual Xbox HID over /dev/uhid, Shizuku and Bluetooth gamepad routing.
- https://github.com/jkBegginer/DualSenseDeadzone — DualSense evdev capture and virtual HID research.
- https://github.com/RikkaApps/Shizuku — privileged shell-UID bridge without root.

## Compatibility

Target device: Samsung Galaxy S26 / Android 17. This has not yet been tested on the target phone. Shizuku activation, /dev/uhid availability, and evdev access depend on the Android build and device policy. A successful APK build does not prove game compatibility.

## Build

Open in Android Studio or use the GitHub Actions debug APK workflow.
