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


# ===================================================================
# Meeting Configuration
# ===================================================================

# Hardcoded meeting ID for Phase 1 POC
# In Phase 2+ this will be provided by the backend when creating a meeting
MEETING_ID = os.getenv("MEETING_ID", "demo-meeting-1")


# ===================================================================
# Audio Capture Configuration
# ===================================================================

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
# "base" is the sweet spot: fast enough for real-time, accurate enough for POC
MODEL_SIZE = os.getenv("WHISPER_MODEL", "tiny")

# Compute type: int8, float16, float32
# int8 is fastest on CPU, float16 for GPU
COMPUTE_TYPE = os.getenv("COMPUTE_TYPE", "int8")

# Device: cpu or cuda (NVIDIA GPU)
DEVICE = os.getenv("DEVICE", "cuda")

# Beam size for decoding — 5 is a good default
# Higher = more accurate but slower
BEAM_SIZE = int(os.getenv("BEAM_SIZE", "4"))


# ===================================================================
# Language Configuration
# ===================================================================

# None means auto-detect language per chunk
# Set to a specific BCP-47 code (e.g., "en", "fr") to force a language
LANGUAGE = os.getenv("LANGUAGE", None)
