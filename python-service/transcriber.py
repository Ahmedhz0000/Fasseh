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
import requests
import string
from datetime import datetime, timezone

# Module-level model instances — loaded once, reused across calls
_model = None

def get_model():
    """
    Lazy-load the Faster-Whisper model (singleton pattern).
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


def transcribe_chunk(audio_chunk, speaker_label: str, language=None, meeting_id: str = None):
    model = get_model()

    # Transcribe the audio chunk
    segments, info = model.transcribe(
        audio_chunk,
        language=language if language is not None else config.LANGUAGE,
        beam_size=config.BEAM_SIZE,
        vad_filter=True,
        vad_parameters=dict(
            min_silence_duration_ms=500,
            speech_pad_ms=200,
        ),
    )

    # Helper to push a single segment to the Spring Boot backend
    def _push_segment(seg_text: str, seg_conf: float, seg_lang: str, seg_speaker: str):
        if meeting_id:
            payload = {
                "meetingId": meeting_id,
                "text": seg_text,
                "speaker": seg_speaker,
                "timestamp": datetime.now(timezone.utc).isoformat(),
                "language": seg_lang,
                "confidence": seg_conf,
            }
            headers = {"X-API-Key": config.API_KEY}
            try:
                requests.post(config.BACKEND_URL, json=payload, headers=headers, timeout=5)
            except Exception:
                pass

    full_text = ""
    total_confidence = 0.0
    segment_count = 0

    for segment in segments:
        # Discard segments that are empty or consist ONLY of punctuation
        cleaned_text = segment.text.translate(str.maketrans('', '', string.punctuation)).strip()
        if not cleaned_text:
            continue
            
        seg_conf = round(max(0.0, min(1.0, 1.0 + segment.avg_logprob)), 3)
        
        # Push the segment using the hardware-determined speaker label
        _push_segment(segment.text, seg_conf, info.language, speaker_label)
        
        full_text += segment.text
        total_confidence += segment.avg_logprob
        segment_count += 1

    text = full_text.strip()
    if not text:
        return None

    avg_confidence = 0.0
    if segment_count > 0:
        avg_logprob = total_confidence / segment_count
        avg_confidence = round(max(0.0, min(1.0, 1.0 + avg_logprob)), 3)

    return {
        "text": text,
        "language": info.language,
        "confidence": avg_confidence,
    }
