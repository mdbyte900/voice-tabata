# Voice Tabata

A simple, hands-free Tabata workout timer for Android (`minSdk 26` / Android 8.0+) that builds structured workouts from your voice—no typing required.

## Features

- **Voice-First Workout Creation**: Tap the microphone and say what you want (for example, *"Give me an 8-minute core Tabata with planks"* or *"20 on 10 off, 8 rounds: burpees, squats, push-ups"*), powered by Android's `SpeechRecognizer`.
- **Gemini AI + Offline Smart Fallback**: Uses Gemini (`gemini-2.5-flash`) structured JSON output when your Gemini API key is configured, or falls back to a built-in offline parser if you haven't added a key yet.
- **Hands-Free Audio Cues & Lock-Screen Timer**: Runs inside a foreground service (`mediaPlayback`) with a partial wake lock, lock-screen Pause/Resume/Stop controls, `TextToSpeech` coaching cues (*"Get ready!"*, *"Work!"*, *"Halfway there!"*, *"Rest! Next up..."*, *"Workout complete!"*), synthesized PCM countdown beeps/horns, vibration pulses, and transient audio ducking for background music.
- **Saved Workouts**: Save and replay your favorite voice-generated workouts locally.

## Installing on Android

1. Open the **[Releases](../../releases)** page and download the `.apk` file directly onto your Android phone.
2. Tap the downloaded `.apk` to install (allow installing unknown apps from your browser/file manager if prompted).
3. Open **Voice Tabata**, tap the **Settings** gear icon, and paste your free Gemini API key from [Google AI Studio](https://aistudio.google.com) (optional—Offline Mode works without a key).

## Building from Source

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
