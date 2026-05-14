# Camera Project App

This is a Kotlin Android Studio project for the CSCE 546 Camera Project.

## What the app does

The app uses the device camera and includes all required camera features:

- Captures still photos
- Records videos
- Turns the torch/flash on and off when the selected camera supports flash
- Switches between the front and rear cameras

Photos are saved to `Pictures/CameraProject`.
Videos are saved to `Movies/CameraProject`.

## How to open it

1. Install Android Studio.
2. Open Android Studio.
3. Choose **Open**.
4. Select the `CameraProjectApp` folder.
5. Let Gradle sync.
6. Run the app on a physical Android phone or an emulator that supports camera input.

A physical phone is usually better for this project because torch/flash may not work correctly on some emulators.

## Important setup notes

- Use Gradle JDK 17 if Android Studio asks.
- If Android Studio says SDK 36 is missing, click **Install missing SDK package**.
- If Gradle sync fails because your Android Studio version is older, either update Android Studio or change the Android Gradle Plugin version in the root `build.gradle.kts` to the version Android Studio recommends.

## Files to submit

Submit these in Blackboard:

1. GitHub repo link containing this Android Studio project.
2. App demonstration PDF or video link.
3. Skill PDF only if you are using this project for one of the required skills.

## Suggested demo screenshots

For the PDF demo, include screenshots of:

1. App opened with camera permission accepted.
2. Rear camera preview.
3. Photo captured and saved.
4. Torch turned on.
5. Front camera preview after switching cameras.
6. Video recording started.
7. Video saved.
8. Gallery or files app showing the saved photo/video.
