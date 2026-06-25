"""
Main Orchestrator REST API — Handles dynamic audio capture, transcription, and HTTP delivery.
Run with: python main.py
"""

import sys
import time
import threading
from datetime import datetime, timezone
import requests
from fastapi import FastAPI, BackgroundTasks, HTTPException
from fastapi.middleware.cors import CORSMiddleware
import uvicorn

import config
from audio_capture import capture_audio_chunks
from transcriber import transcribe_chunk, get_model

# Initialize the FastAPI Application
app = FastAPI(title="Real-Time Meeting Transcription API Service", version="1.0.0")

# Enable CORS so your Angular application (on port 4200) can securely communicate with it
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:4200", "http://127.0.0.1:4200"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Global dictionary to manage and share active streaming states across threads
session_state = {
    "is_running": False,
    "active_meeting_id": None
}

# Global variable to keep the meeting ID used by the Python pipeline
current_meeting_id: str | None = None

@app.get("/health")
def health_check():
    """Verify that the FastAPI service is online and responsive."""
    return {"status": "ok"}

def check_backend_health():
    """Verify Spring Boot backend is running before accepting transcription requests."""
    print(f"[Main API] Checking backend health at: {config.BACKEND_HEALTH_URL}")
    headers = {"X-API-Key": config.API_KEY}
    for attempt in range(1, 6):
        try:
            response = requests.get(config.BACKEND_HEALTH_URL, headers=headers, timeout=3)
            if response.status_code == 200:
                print(f"[Main API] Backend is running! OK\n")
                return True
        except requests.ConnectionError:
            pass
        print(f"[Main API] Attempt {attempt}/5 — Backend not reachable. Retrying in 2s...")
        time.sleep(2)
    return False

def send_to_backend(text, language, confidence, current_meeting_id, speaker="Speaker 1"):
    """Send a transcription chunk to Spring Boot via HTTP POST using the active meeting ID."""
    payload = {
        "meetingId": current_meeting_id,  # Dynamically passed from the active session
        "text": text,
        "speaker": speaker,
        "timestamp": datetime.now(timezone.utc).isoformat(),
        "language": language,
        "confidence": confidence,
    }
    headers = {"X-API-Key": config.API_KEY}
    try:
        response = requests.post(config.BACKEND_URL, json=payload, headers=headers, timeout=5)
        return response.status_code == 200
    except (requests.ConnectionError, requests.Timeout):
        return False

def transcription_pipeline_worker(meeting_id: str, language: str = None, chunk_duration: int = 3):
    """Runs the continuous capture -> transcribe loop on a dedicated background thread."""
    global session_state
    print(f"\n" + "="*50)
    print(f"[Worker] Starting live microphone capture stream for Meeting ID: {meeting_id}")
    print(f"[Worker] Language: {language if language else 'auto'}, Chunk Duration: {chunk_duration}s")
    print("="*50 + "\n")
    
    chunk_count = 0
    try:
        # Loop through mic chunks; constantly checks if the user hit "stop" in the UI
        for audio_chunk, speaker_label in capture_audio_chunks(chunk_duration=chunk_duration):
            if not session_state["is_running"]:
                break
                
            chunk_count += 1
            result = transcribe_chunk(audio_chunk, speaker_label, language=language, meeting_id=meeting_id)

            if result is None:
                print(f"  [Chunk {chunk_count} | {speaker_label}] (silence — skipped)")
                continue

            lang_tag = f"[{result['language']}]" if result.get('language') else ""
            conf_tag = f"({result['confidence']:.0%})" if result.get('confidence') else ""
            print(f"  [Chunk {chunk_count} | {speaker_label}] {lang_tag} {conf_tag} {result['text']}")

            success = send_to_backend(
                text=result["text"],
                language=result.get("language", "unknown"),
                confidence=result.get("confidence", 0.0),
                current_meeting_id=meeting_id,
                speaker=speaker_label
            )

            if not success:
                print(f"  [Chunk {chunk_count}] WARNING: Failed to ingest chunk to Spring Boot")

    except Exception as e:
        print(f"[Worker] Pipeline encountered an exception: {e}")
    finally:
        print(f"\n[Worker] Stopped stream for Meeting ID: {meeting_id}. Chunks: {chunk_count}\n")

@app.post("/api/transcribe/start/{meeting_id}")
def start_transcription(
    meeting_id: str, 
    background_tasks: BackgroundTasks, 
    language: str = None, 
    chunk_duration: int = 3
):
    """Triggered by Angular to turn on microphone capture with dynamic configurations."""
    global session_state
    
    if session_state["is_running"]:
        raise HTTPException(
            status_code=400, 
            detail=f"Transcription is already actively running for Meeting ID: {session_state['active_meeting_id']}"
        )
        
    session_state["is_running"] = True
    session_state["active_meeting_id"] = meeting_id
    # Track the current meeting globally for stop validation and backend payloads
    global current_meeting_id
    current_meeting_id = meeting_id
    
    target_lang = None if not language or language.lower() == "auto" else language.lower()
    
    # Hand off the blocking microphone loop to a background task so the API remains responsive
    background_tasks.add_task(
        transcription_pipeline_worker, 
        meeting_id=meeting_id, 
        language=target_lang, 
        chunk_duration=chunk_duration
    )
    return {
        "status": "started", 
        "meeting_id": meeting_id,
        "language": target_lang,
        "chunk_duration": chunk_duration
    }

@app.post("/api/transcribe/stop/{meeting_id}")
def stop_transcription(meeting_id: str):
    """Endpoint to safely shut down microphone recording loops for a specific meeting."""
    global session_state, current_meeting_id
    if not session_state["is_running"]:
        return {"status": "already_stopped"}
    # Only stop if IDs match (prevent accidental stop of other sessions)
    if current_meeting_id and current_meeting_id != meeting_id:
        return {"status": "mismatch", "message": f"Running meeting {current_meeting_id}, cannot stop {meeting_id}"}
    session_state["is_running"] = False
    stopped_id = session_state["active_meeting_id"]
    session_state["active_meeting_id"] = None
    current_meeting_id = None
    return {"status": "stopped", "meeting_id": stopped_id}

# Duplicate endpoints with /api/auth prefix for Angular compatibility
@app.post("/api/auth/transcribe/start/{meeting_id}")
def start_transcription_auth(
    meeting_id: str,
    background_tasks: BackgroundTasks,
    language: str = None,
    chunk_duration: int = 3,
):
    """Alias for start_transcription to match Angular's auth-prefixed URL."""
    return start_transcription(meeting_id, background_tasks, language, chunk_duration)

@app.post("/api/auth/transcribe/stop/{meeting_id}")
def stop_transcription_auth(meeting_id: str):
    """Alias for stop_transcription to match Angular's auth-prefixed URL."""
    return stop_transcription(meeting_id)

if __name__ == "__main__":
    # Parse command line arguments
    import argparse
    parser = argparse.ArgumentParser(description="Real-Time Meeting Transcription API Service")
    parser.add_argument("--meeting-id", type=str, help="Default meeting ID to use")
    args, unknown = parser.parse_known_args()
    if args.meeting_id:
        config.MEETING_ID = args.meeting_id
        print(f"[Main API] Overriding default Meeting ID from command line: {config.MEETING_ID}")

    # Pre-boot validation checks
    if not check_backend_health():
        print("[Main API] ERROR: Cannot start API service because Spring Boot is down.")
        sys.exit(1)

    print("[Main API] Pre-loading the Whisper transcription model...")
    get_model()

    print("[Main API] Starting continuous FastAPI server on port 8000...")
    # reload=False so the pre-loaded model stays in memory.
    # If you want hot-reload during development, run:
    #   uvicorn main:app --host 127.0.0.1 --port 8000 --reload
    uvicorn.run(app, host="127.0.0.1", port=8000)

