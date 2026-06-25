"""
Configuration for the Python speech recognition service.

All settings are centralized here so they can be changed without touching
business logic. In production, these would come from environment variables
or a .env file.

Why a dedicated config module?
- Single source of truth for all tuneable parameters.
- Easy to see what can be changed at a glance.
- Prevents magic numbers scattered across the codebase.
"""

import os


# ===================================================================
# Spring Boot Backend Configuration
# ===================================================================

# URL where Spring Boot receives transcription chunks
BACKEND_URL = os.getenv("BACKEND_URL", "http://localhost:8080/api/ingest/transcript")

# Health check endpoint to verify backend is running before we start
BACKEND_HEALTH_URL = os.getenv("BACKEND_HEALTH_URL", "http://localhost:8080/api/ingest/health")

# API key for authentication with the Spring Boot ingest endpoint
API_KEY = os.getenv("API_KEY", "transcription-service-api-key-secure-12345")


# ===================================================================
# Meeting Configuration
# ===================================================================

# Hardcoded meeting ID for Phase 1 POC
# In Phase 2+ this will be provided by the backend when creating a meeting
MEETING_ID = os.getenv("MEETING_ID", "1")


# ===================================================================
# Audio Capture Configuration
# ===================================================================

# Local Microphone (Your Voice) - e.g., Realtek Array
LOCAL_AUDIO_DEVICE_INDEX = int(os.getenv("LOCAL_AUDIO_DEVICE_INDEX", "-1")) # Set -1 for auto-detect

# Remote Audio (Teams/Zoom) - e.g., VB-Audio Virtual Cable
REMOTE_AUDIO_DEVICE_INDEX = int(os.getenv("REMOTE_AUDIO_DEVICE_INDEX", "-1")) # Set -1 for auto-detect

# Sample rate in Hz — 16000 is optimal for Whisper models
# Higher rates waste bandwidth without improving accuracy
SAMPLE_RATE = int(os.getenv("SAMPLE_RATE", "16000"))

# Duration of each audio chunk in seconds
# 3 seconds balances latency vs. transcription accuracy:
# - Too short (< 2s): Whisper produces fragmented, low-quality output
# - Too long (> 5s):  Noticeable delay before subtitles appear
CHUNK_DURATION = int(os.getenv("CHUNK_DURATION", "3"))

# Number of audio channels — 1 (mono) is all Whisper needs
CHANNELS = 1


# ===================================================================
# Faster-Whisper Configuration
# ===================================================================

# Model size: tiny, base, small, medium, large-v2, large-v3
# "base" is the sweet spot: fast enough for real-time on CPU, accurate enough
# for a POC. "tiny" is faster but noticeably less accurate.
MODEL_SIZE = os.getenv("WHISPER_MODEL", "base")

# Device: cpu or cuda (NVIDIA GPU)
# Auto-detect GPU if available; fall back to CPU.
try:
    import torch
    _has_cuda = torch.cuda.is_available()
except Exception:
    _has_cuda = False
DEVICE = os.getenv("DEVICE", "cuda" if _has_cuda else "cpu")

# Compute type: int8, float16, float32
# Choose sensible default based on device: float16 for GPU, int8 for CPU.
if os.getenv("COMPUTE_TYPE"):
    COMPUTE_TYPE = os.getenv("COMPUTE_TYPE")
else:
    COMPUTE_TYPE = "float16" if DEVICE == "cuda" else "int8"

# Debug output – shows selected device and compute type at startup
print(f"[Config] Using device: {DEVICE}, compute type: {COMPUTE_TYPE}")

# Beam size for decoding
# 1 = greedy (fastest), 5 = most accurate.
# 3 gives a great speed/accuracy balance on CPU.
BEAM_SIZE = int(os.getenv("BEAM_SIZE", "3"))


# ===================================================================
# Language Configuration
# ===================================================================

# None means auto-detect language per chunk
# Set to a specific BCP-47 code (e.g., "en", "fr") to force a language
LANGUAGE = os.getenv("LANGUAGE", None)
