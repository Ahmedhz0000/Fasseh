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

def check_backend_health():
    """Verify Spring Boot backend is running before accepting transcription requests."""
    print(f"[Main API] Checking backend health at: {config.BACKEND_HEALTH_URL}")
    for attempt in range(1, 6):
        try:
            response = requests.get(config.BACKEND_HEALTH_URL, timeout=3)
            if response.status_code == 200:
                print(f"[Main API] Backend is running! ✓\n")
                return True
        except requests.ConnectionError:
            pass
        print(f"[Main API] Attempt {attempt}/5 — Backend not reachable. Retrying in 2s...")
        time.sleep(2)
    return False

def send_to_backend(text, language, confidence, current_meeting_id):
    """Send a transcription chunk to Spring Boot via HTTP POST using the active meeting ID."""
    payload = {
        "meetingId": current_meeting_id,  # Dynamically passed from the active session
        "text": text,
        "speaker": "Speaker 1",
        "timestamp": datetime.now(timezone.utc).isoformat(),
        "language": language,
        "confidence": confidence,
    }
    try:
        response = requests.post(config.BACKEND_URL, json=payload, timeout=5)
        return response.status_code == 200
    except (requests.ConnectionError, requests.Timeout):
        return False

def transcription_pipeline_worker(meeting_id: str):
    """Runs the continuous capture -> transcribe loop on a dedicated background thread."""
    global session_state
    print(f"\n" + "="*50)
    print(f"[Worker] Starting live microphone capture stream for Meeting ID: {meeting_id}")
    print("="*50 + "\n")
    
    chunk_count = 0
    try:
        # Loop through mic chunks; constantly checks if the user hit "stop" in the UI
        for audio_chunk in capture_audio_chunks():
            if not session_state["is_running"]:
                break
                
            chunk_count += 1
            result = transcribe_chunk(audio_chunk)

            if result is None:
                print(f"  [Chunk {chunk_count}] (silence — skipped)")
                continue

            lang_tag = f"[{result['language']}]" if result.get('language') else ""
            conf_tag = f"({result['confidence']:.0%})" if result.get('confidence') else ""
            print(f"  [Chunk {chunk_count}] {lang_tag} {conf_tag} {result['text']}")

            success = send_to_backend(
                text=result["text"],
                language=result.get("language", "unknown"),
                confidence=result.get("confidence", 0.0),
                current_meeting_id=meeting_id
            )

            if not success:
                print(f"  [Chunk {chunk_count}] WARNING: Failed to ingest chunk to Spring Boot")

    except Exception as e:
        print(f"[Worker] Pipeline encountered an exception: {e}")
    finally:
        print(f"\n[Worker] Stopped stream for Meeting ID: {meeting_id}. Chunks: {chunk_count}\n")

@app.post("/api/transcribe/start/{meeting_id}")
def start_transcription(meeting_id: str, background_tasks: BackgroundTasks):
    """Triggered by Angular to turn on microphone capture with a real database ID."""
    global session_state
    
    if session_state["is_running"]:
        raise HTTPException(
            status_code=400, 
            detail=f"Transcription is already actively running for Meeting ID: {session_state['active_meeting_id']}"
        )
        
    session_state["is_running"] = True
    session_state["active_meeting_id"] = meeting_id
    
    # Hand off the blocking microphone loop to a background task so the API remains responsive
    background_tasks.add_task(transcription_pipeline_worker, meeting_id)
    return {"status": "started", "meeting_id": meeting_id}

@app.post("/api/transcribe/stop")
def stop_transcription():
    """Triggered by Angular to safely shut down microphone recording loops."""
    global session_state
    if not session_state["is_running"]:
        return {"status": "already_stopped"}
        
    session_state["is_running"] = False
    stopped_id = session_state["active_meeting_id"]
    session_state["active_meeting_id"] = None
    return {"status": "stopped", "meeting_id": stopped_id}

if __name__ == "__main__":
    # Pre-boot validation checks
    if not check_backend_health():
        print("[Main API] ERROR: Cannot start API service because Spring Boot is down.")
        sys.exit(1)

    print("[Main API] Pre-loading the Whisper transcription model...")
    get_model()

    print("[Main API] Starting continuous FastAPI server on port 8000...")
    uvicorn.run("main:app", host="127.0.0.1", port=8000, reload=True)
