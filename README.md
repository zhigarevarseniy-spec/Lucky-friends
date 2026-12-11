# Lucky Friends

An original Android party-game prototype inspired by social multiplayer party games. It uses fictional points only: no real-money betting, payments, or cash-out.

## Build an APK
1. Open the **Actions** tab.
2. Select **Build Android APK** and press **Run workflow** (or push a commit to `main`).
3. When the run finishes, open it and download the `LuckyFriends-debug-apk` artifact.
4. Extract the ZIP and install `app-debug.apk` on an Android device. You may need to allow installation from your browser/files app.

## Current prototype
- Native Android shell with a local HTML game screen in WebView (Java).
- Early 3D-style lobby prototype rendered on a canvas.
- Touch joystick on the lower-left to walk.
- Drag on the right side of the screen to rotate the camera.
- WASD / arrow keys work with a physical keyboard.
- A few placeholder characters and arcade cabinets are included to test the lobby layout.

## Not implemented yet
- Real online or local Wi-Fi multiplayer; the other characters are placeholders.
- Character selection, chat, interactive arcade games, and shared rooms.
- The current lobby is an early prototype, not final 3D production graphics.

## Roadmap
1. Improve lobby layout, movement, camera, and interactions.
2. Add room creation/joining and local Wi-Fi multiplayer synchronization.
3. Add playable mini-games, starting with dice.
4. Add character customization, sound, and visual polish.
