# test_mic.py
import sounddevice as sd, os

print("\n=== Available Input Devices ===")
for i, dev in enumerate(sd.query_devices()):
    if dev["max_input_channels"] > 0:
        default = " << DEFAULT >>" if i == sd.default.device[0] else ""
        print(f"[{i}] {dev['name']} (channels: {dev['max_input_channels']}){default}")

# -------------------------------------------------
# Record a short 2‑second clip (16 kHz, mono)
samplerate = int(os.getenv("SAMPLE_RATE", "16000"))
channels    = int(os.getenv("CHANNELS", "1"))
duration    = 2  # seconds

print("\nAttempting a 2‑second recording …")
try:
    audio = sd.rec(int(samplerate * duration), samplerate=samplerate,
                   channels=channels, dtype="float32")
    sd.wait()
    print("✅  Recorded shape:", audio.shape)
    print("First 5 samples:", audio.flatten()[:5])
except Exception as e:
    print("❌  Recording error:", e)
