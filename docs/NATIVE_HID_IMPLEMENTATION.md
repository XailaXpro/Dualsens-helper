# Native HID implementation plan

## Goal
Make Geometry Dash receive a real gamepad state, not a sequence of touch gestures.

## Input contract
- Button down: set the corresponding HID button bit.
- Button up: clear that bit immediately.
- Left/right sticks: continuously forward normalized X/Y values with calibrated center and dead zone.
- Triggers: continuously forward 0..1 values.
- Disconnect/service stop: publish a neutral report before removing the virtual device.

## Pipeline
DualSense Bluetooth HID
  -> Android evdev input node
  -> Shizuku shell-UID input reader (EVIOCGRAB)
  -> DualSense event/state parser
  -> configurable mapping
  -> Xbox Wireless HID report encoder
  -> /dev/uhid virtual device
  -> Android InputReader
  -> Geometry Dash

## Why not Accessibility gestures
Accessibility gestures can synthesize touch strokes but cannot register a system-wide native gamepad device or analog axes. Repeated taps were therefore removed from the prototype.

## Implementation sequence
1. Detect Shizuku availability and request permission.
2. Add a Shizuku UserService and native evdev reader; identify the DualSense event node by VID/PID and name.
3. Confirm raw button/axis events on the Galaxy S26; support reconnect and safe neutralization.
4. Create a virtual HID device and verify it appears in Android InputManager / `dumpsys input`.
5. Implement mappings and calibration UI.
6. Test held input and stick behavior in Geometry Dash modes.

## References
- https://github.com/Foxnet-Lab/GhostPad
- https://github.com/jkBegginer/DualSenseDeadzone
- https://github.com/RikkaApps/Shizuku
