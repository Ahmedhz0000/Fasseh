"""
Audio capture module — records microphone input in chunks.

Architecture:
    This module is responsible for ONE thing: capturing raw audio from the
    system microphone and yielding it as numpy arrays. It knows nothing
    about transcription, networking, or the backend.

    The generator pattern (yield) lets main.py consume chunks in a simple
    for-loop without managing threads or callbacks manually.

Why sounddevice?
    - Cross-platform (Windows, macOS, Linux) via PortAudio
    - Simple blocking API perfect for our use case
    - Returns numpy arrays that Faster-Whisper accepts directly
    - No need for PyAudio (which has complex Windows build requirements)
"""

import numpy as np
import sounddevice as sd
import config


def list_audio_devices():
    """
    Print all available audio input devices.
    Useful for debugging when the microphone isn't detected.
    Call this before starting capture to verify the correct device.
    """
    print("\n=== Available Audio Input Devices ===")
    devices = sd.query_devices()
    for i, device in enumerate(devices):
        if device['max_input_channels'] > 0:
            marker = " <<<< DEFAULT" if i == sd.default.device[0] else ""
            print(f"  [{i}] {device['name']} (channels: {device['max_input_channels']}){marker}")
    print()


def capture_audio_chunks():
    """
    Generator that yields audio chunks from the default microphone.

    Each chunk is a 1D numpy float32 array of length:
        SAMPLE_RATE * CHUNK_DURATION (e.g., 16000 * 3 = 48000 samples)

    Yields:
        np.ndarray: Audio samples as float32 in range [-1.0, 1.0]

    Usage:
        for chunk in capture_audio_chunks():
            transcribe(chunk)

    Why a generator?
        - Memory efficient: only one chunk in memory at a time
        - Clean control flow: main.py just iterates
        - Easy to stop: break from the loop or Ctrl+C
    """
    list_audio_devices()

    print(f"[Audio] Recording from default microphone...")
    print(f"[Audio] Sample rate: {config.SAMPLE_RATE} Hz")
    print(f"[Audio] Chunk duration: {config.CHUNK_DURATION}s")
    print(f"[Audio] Press Ctrl+C to stop.\n")

    while True:
        try:
            # sd.rec() blocks for CHUNK_DURATION seconds, recording audio
            # dtype='float32' gives us normalized [-1.0, 1.0] samples
            # which is exactly what Faster-Whisper expects
            audio = sd.rec(
                frames=config.SAMPLE_RATE * config.CHUNK_DURATION,
                samplerate=config.SAMPLE_RATE,
                channels=config.CHANNELS,
                dtype='float32'
            )
            # Wait for the recording to complete
            sd.wait()

            # Flatten from (samples, 1) to (samples,) — Whisper expects 1D
            yield audio.flatten()

        except KeyboardInterrupt:
            print("\n[Audio] Recording stopped by user.")
            break
        except Exception as e:
            print(f"[Audio] Error during recording: {e}")
            break
