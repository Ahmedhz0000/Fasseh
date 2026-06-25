# demo_worker.py — quick end-to-end test of the transcription pipeline
# Usage:  python demo_worker.py
# Speak into the microphone for ~12 seconds. You should see transcribed text.

import time
from audio_capture import capture_audio_chunks
from transcriber import transcribe_chunk, get_model


def run_demo(seconds: int = 12):
    print("[Demo] Loading Faster-Whisper model ...")
    model = get_model()

    start = time.time()
    chunk_no = 0
    for chunk in capture_audio_chunks():
        chunk_no += 1
        print(f"[Demo] Got audio chunk #{chunk_no}")
        result = transcribe_chunk(chunk)

        if result:
            txt = result["text"].strip()
            lang = result.get("language", "?")
            conf = result.get("confidence", 0)
            print(f"[Demo] >>> TRANSCRIBED: {txt}")
            print(f"         lang={lang}  confidence={conf:.0%}")
        else:
            print("[Demo] (silence - skipped)")

        if time.time() - start > seconds:
            break

    print(f"\n[Demo] Finished after {seconds} seconds")


if __name__ == "__main__":
    run_demo()
