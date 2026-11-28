# HSC Study Library

An offline Android library for PDFs you have the right to use: your own notes, official free textbooks, or material whose owner has given permission.

## Get the APK with GitHub (no Android Studio)
1. Create a new GitHub repository.
2. Upload the CONTENTS of this folder to it, so that `settings.gradle.kts` is at the top level.
3. Make sure `.github/workflows/build-apk.yml` was uploaded. Hidden folders are sometimes skipped; if so, use "Add file > Create new file", type that path, and paste the file's text.
4. Open the Actions tab, choose "Build Android APK", and run it.
5. When it finishes, download the `HSC-Study-Library-debug` artifact, unzip it, and install the APK.

## Or with Android Studio
Open the folder, wait for Gradle sync, then Build > Build APK(s).

## Limits
- PDFs are listed on this phone only. Sharing with other students needs a server.
- The app links to the original file. If you move or delete it, add it again.
- PDFs open in the phone's PDF reader.
- The admin code is stored in the app, so it is not real security.
