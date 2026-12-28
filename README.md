# DualSense Bridge

Android companion app for using a PlayStation DualSense controller in Geometry Dash.

## Current state

- Dashboard and DualSense device detection.
- Controller button event monitor through Android Accessibility key filtering.
- Button capture preference for the future mapping layer.
- Geometry Dash launcher.

**Important:** repeated synthetic touch taps have been removed. They are not equivalent to a native held gamepad button and cannot provide continuous analog stick axes. This build is a controller-event monitor, not yet a full virtual gamepad.

## Target architecture: native virtual HID

The next implementation stage is based on the open-source `/dev/uhid` + Shizuku approach:

1. Read the physical DualSense Bluetooth HID input, including button transitions and analog axes.
2. Exclusively grab the physical input event node so Android does not receive duplicate input.
3. Create a virtual Xbox Wireless HID device via `/dev/uhid` under Shizuku's shell-UID service.
4. Forward each button press/release as a real state transition and stream analog stick values.
5. Add editable mappings, dead-zone calibration, connection recovery, and diagnostics.

Research references:
- [GhostPad](https://github.com/Foxnet-Lab/GhostPad) — virtual Xbox HID over `/dev/uhid`, Shizuku, generic Bluetooth HID routing.
- [DualSenseDeadzone](https://github.com/jkBegginer/DualSenseDeadzone) — DualSense-specific evdev capture and virtual DualSense HID research.
- [Shizuku](https://github.com/RikkaApps/Shizuku) — privileged shell-UID bridge without root.

## Compatibility notes

This architecture requires Shizuku activation (normally via Android Wireless debugging). Whether Samsung's Android 17 firmware exposes the DualSense input nodes and permits the required evdev grab must be verified on the target Galaxy S26. A successful build alone does not prove Geometry Dash compatibility.

## Build

Open in Android Studio or run the repository's GitHub Actions workflow to build the debug APK.
