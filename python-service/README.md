# Python Speech Service — Setup Guide (Windows)

## Prerequisites
- Python 3.10+ (you have 3.14 ✓)
- A working microphone

## Installation

### 1. Create a virtual environment
```powershell
cd python-service
python -m venv venv
.\venv\Scripts\Activate.ps1
```

### 2. Install dependencies
```powershell
pip install -r requirements.txt
```

> **Note**: `faster-whisper` will download the model weights (~150MB for "base")
> on the first run. This is a one-time download.

### 3. Verify microphone access
```powershell
python -c "import sounddevice; print(sounddevice.query_devices())"
```
You should see your microphone listed. If not, check Windows sound settings.

## Running

### Make sure Spring Boot is running first!
The Python service sends transcription chunks to `http://localhost:8080`.

### Start transcription
```powershell
python main.py
```

### What you'll see
```
============================================================
  Real-Time Meeting Transcription Service
  Phase 1 — Proof of Concept
============================================================
  Meeting ID : demo-meeting-1
  Model      : base
  Language   : Auto-detect
  Backend    : http://localhost:8080/api/ingest/transcript
============================================================

[Main] Checking backend health at: http://localhost:8080/api/ingest/health
[Main] Backend is running! ✓

[Transcriber] Loading Faster-Whisper model: base
[Transcriber] Model loaded successfully!

[Main] Starting live transcription...

[Audio] Recording from default microphone...
  [Chunk 1] [en] (87%) Hello, how are you?
  [Chunk 2] [en] (92%) I'm doing great, thanks.
  [Chunk 3] (silence — skipped)
```

## Configuration

All settings can be overridden via environment variables:

| Variable | Default | Description |
|----------|---------|-------------|
| `BACKEND_URL` | `http://localhost:8080/api/ingest/transcript` | Spring Boot ingest endpoint |
| `MEETING_ID` | `demo-meeting-1` | Hardcoded meeting ID for Phase 1 |
| `WHISPER_MODEL` | `base` | Model size: tiny, base, small, medium |
| `DEVICE` | `cpu` | `cpu` or `cuda` (NVIDIA GPU) |
| `COMPUTE_TYPE` | `int8` | `int8` (CPU), `float16` (GPU) |
| `SAMPLE_RATE` | `16000` | Audio sample rate in Hz |
| `CHUNK_DURATION` | `3` | Seconds per audio chunk |
| `LANGUAGE` | `None` | Force language or None for auto-detect |

## Troubleshooting

### "No module named 'sounddevice'"
Make sure you activated the virtual environment:
```powershell
.\venv\Scripts\Activate.ps1
```

### "No input device found"
Check Windows Settings → Sound → Input and make sure a microphone is selected.

### "Backend not reachable"
Start Spring Boot first:
```powershell
cd ..\backend
.\mvnw.cmd spring-boot:run
```
