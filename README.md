# DualSense Bridge

An Android companion app prototype for using a PlayStation DualSense controller in games that do not properly support gamepads.

## Current milestone: 0.1.0

- [x] Compose-based colorful dashboard
- [x] Detect connected physical gamepads and joysticks, including DualSense name variants
- [x] Geometry Dash starter profile
- [x] Accessibility service declaration with gesture capability and hardware-key filtering
- [ ] Verify controller key delivery on real Android devices
- [ ] Calibrate touch position and add editable mappings
- [ ] Build and test APK on phone and tablet

## Important limitations

Android does not expose a universal, ordinary-app API for creating a system-wide virtual gamepad. This prototype uses an Accessibility Service to attempt to translate the DualSense Cross/A button into a short screen tap. Android versions, controller firmware, OEM behavior, and game input handling can affect whether this works. The app must be explicitly enabled in Android Accessibility settings. It does not bypass game protections or grant root privileges.

## Build

Open this project in Android Studio and build the app debug variant, or use the included GitHub Actions workflow.
