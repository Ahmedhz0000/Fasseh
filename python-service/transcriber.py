"""
Transcription module — converts audio chunks to text using Faster-Whisper.

Architecture:
    This module is responsible for ONE thing: taking a numpy audio array
    and returning transcribed text with metadata. It knows nothing about
    audio capture, networking, or the backend.

Why Faster-Whisper instead of OpenAI Whisper?
    - 4x faster inference on CPU via CTranslate2 optimization
    - Lower memory footprint (int8 quantization)
    - Same accuracy as the original Whisper
    - Auto language detection works out of the box
    - No internet connection required — fully offline

Model loading strategy:
    The model is loaded ONCE at module initialization (via get_model())
    and reused for every chunk. Loading the model takes 5-15 seconds
    depending on size, but inference per chunk is sub-second.
"""

from faster_whisper import WhisperModel
import config


# Module-level model instance — loaded once, reused across calls
_model = None


def get_model():
    """
    Lazy-load the Faster-Whisper model (singleton pattern).

    The model is loaded on first call and cached for subsequent calls.
    This avoids re-loading the model for every audio chunk (which would
    take seconds each time).

    Returns:
        WhisperModel: The loaded transcription model
    """
    global _model
    if _model is None:
        print(f"[Transcriber] Loading Faster-Whisper model: {config.MODEL_SIZE}")
        print(f"[Transcriber] Device: {config.DEVICE}, Compute type: {config.COMPUTE_TYPE}")
        print(f"[Transcriber] This may take 10-30 seconds on first run (downloading model)...\n")

        _model = WhisperModel(
            model_size_or_path=config.MODEL_SIZE,
            device=config.DEVICE,
            compute_type=config.COMPUTE_TYPE,
        )

        print(f"[Transcriber] Model loaded successfully!\n")
    return _model


def transcribe_chunk(audio_chunk):
    """
    Transcribe a single audio chunk using Faster-Whisper.

    Args:
        audio_chunk (np.ndarray): 1D float32 audio array from audio_capture.py

    Returns:
        dict or None: Transcription result with fields:
            - text (str): The transcribed text
            - language (str): Detected language code (e.g., "en", "fr")
            - confidence (float): Average confidence score (0.0 - 1.0)
            Returns None if no speech was detected in the chunk.

    How it works:
        1. Faster-Whisper processes the audio array directly (no temp files)
        2. Auto-detects the language (unless config.LANGUAGE is set)
        3. Returns segments with timestamps and confidence scores
        4. We concatenate all segments into a single text string
    """
    model = get_model()

    # Transcribe the audio chunk
    # - language=None enables auto-detection
    # - beam_size controls accuracy vs speed tradeoff
    # - vad_filter=True skips silent portions (reduces hallucinations)
    segments, info = model.transcribe(
        audio_chunk,
        language=config.LANGUAGE,
        beam_size=config.BEAM_SIZE,
        vad_filter=True,          # Voice Activity Detection — skips silence
        vad_parameters=dict(
            min_silence_duration_ms=800,  # Minimum silence to trigger VAD
        ),
    )

    # Collect all segments into a single text
    full_text = ""
    total_confidence = 0.0
    segment_count = 0

    for segment in segments:
        full_text += segment.text
        total_confidence += segment.avg_logprob
        segment_count += 1

    # Skip empty results (silence, noise, no speech detected)
    text = full_text.strip()
    if not text:
        return None

    # Convert log probability to a 0-1 confidence score
    # avg_logprob is typically between -1.0 (low confidence) and 0.0 (high confidence)
    avg_confidence = 0.0
    if segment_count > 0:
        avg_logprob = total_confidence / segment_count
        # Normalize: -1.0 → 0.0, 0.0 → 1.0
        avg_confidence = round(max(0.0, min(1.0, 1.0 + avg_logprob)), 3)

    return {
        "text": text,
        "language": info.language,
        "confidence": avg_confidence,
    }
