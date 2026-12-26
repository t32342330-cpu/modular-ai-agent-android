# Modular AI Agent Android Client

This is a small Android companion client for the existing Modular AI Agent server. It does **not** bundle the Python backend, model weights, or Android inference runtime. Run the assistant on a supported computer, make its web interface reachable through a trusted HTTPS endpoint, then enter that URL in the Android app.

## Security and device permissions

- The client rejects non-HTTPS server URLs and disables cleartext traffic.
- Camera and microphone access are granted only for the currently connected HTTPS origin, only after Android's own runtime permission prompt, and only when requested by the web page.
- Camera/microphone permission is not identity verification. Enroll and configure the registered user in the assistant backend; the backend remains responsible for authorization.
- Screen capture and the desktop virtual-world controller are not exposed by this companion client.
- Do not expose an unauthenticated assistant server directly to the public internet. Use a protected HTTPS reverse proxy or private VPN and configure server-side authentication.

## Build an APK

The GitHub Actions workflow builds the release variant on pushes to `main` and on manual runs. It publishes the unsigned release APK and matching Android signing tools as the `modular-ai-agent-android-release-build` artifact for 30 days. The distributable APK must be signed with a private release key; never commit that key or its password.

The build requires JDK 17, Gradle 8.9, Android SDK platform 35, and Android build tools 35.0.0. The workflow downloads these on its GitHub-hosted runner; no Android SDK is installed on the developer's machine by this repository.

To build locally after installing those tools:

```sh
gradle --no-daemon assembleRelease
```

The unsigned output is `app/build/outputs/apk/release/app-release-unsigned.apk`.
