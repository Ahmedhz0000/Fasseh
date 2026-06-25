"""
Audio capture module — records local mic and remote audio in parallel.

Host API Strategy (Windows):
    PortAudio on Windows exposes the same physical device through multiple
    host APIs: WDM-KS, MME, DirectSound, and WASAPI.
    This module finds the VB-CABLE entry that belongs to MME or WASAPI
    instead of letting PortAudio blindly default to WDM-KS.

Dual-Stream Strategy:
    Instead of using AI to separate speakers, we physically record two streams:
    1. Local Mic -> Hardcoded to "Speaker 1"
    2. Remote Cable -> Hardcoded to "Speaker 2"
"""

import time
import queue
import threading
import numpy as np
import sounddevice as sd
import scipy.signal as sps
from math import gcd
import config

# Whisper requires 16 kHz audio.
TARGET_SAMPLE_RATE = 16_000

# Probe order: most VB-CABLE drivers accept 44100 or 48000.
PROBE_RATES = [44_100, 48_000, 16_000, 22_050, 32_000]

# Preferred host APIs in order. MME is the most permissive (shared mode).
PREFERRED_HOST_APIS = ["MME", "Windows WASAPI", "Windows DirectSound"]


def _find_shared_mode_device(name_fragment: str, is_input: bool = True) -> int | None:
    """
    Search all devices for one whose name contains `name_fragment` AND
    whose host API is one of our preferred shared-mode APIs.
    """
    host_apis = sd.query_hostapis()
    devices   = sd.query_devices()

    api_name_map = {i: api["name"] for i, api in enumerate(host_apis)}

    for preferred in PREFERRED_HOST_APIS:
        for idx, dev in enumerate(devices):
            if is_input and dev["max_input_channels"] < 1:
                continue
            api_name = api_name_map.get(dev["hostapi"], "")
            if preferred.lower() in api_name.lower() and name_fragment.lower() in dev["name"].lower():
                print(f"[Audio] Found '{dev['name']}' on '{api_name}' (index {idx}) — shared mode ✓")
                return idx
    return None


def _detect_sample_rate(device_index: int) -> int:
    """Probe the device with standard sample rates and return the first accepted."""
    for rate in PROBE_RATES:
        try:
            sd.check_input_settings(device=device_index, samplerate=rate, channels=config.CHANNELS)
            return rate
        except Exception:
            continue
    print(f"[Audio] WARNING: No standard rate accepted for device {device_index}. Defaulting to 44100 Hz.")
    return 44_100


def _resample(audio: np.ndarray, orig_rate: int, target_rate: int) -> np.ndarray:
    """Resample a 1-D float32 array from orig_rate to target_rate."""
    if orig_rate == target_rate:
        return audio
    g    = gcd(target_rate, orig_rate)
    up   = target_rate // g
    down = orig_rate   // g
    return sps.resample_poly(audio, up, down).astype(np.float32)


def list_audio_devices():
    print("\n=== Available Input Devices ===")
    host_apis = sd.query_hostapis()
    for i, dev in enumerate(sd.query_devices()):
        if dev["max_input_channels"] > 0:
            api = host_apis[dev["hostapi"]]["name"]
            print(f"  [{i}] {dev['name']}  |  {api}  (ch: {dev['max_input_channels']})")
    print()


def _record_stream_worker(device_idx: int, speaker_label: str, chunk_duration: int, out_queue: queue.Queue, stop_event: threading.Event):
    """
    Worker thread that records audio from a single device and puts chunks into a queue.
    """
    try:
        capture_rate = _detect_sample_rate(device_idx)
        print(f"[Audio] Thread started for {speaker_label} on device {device_idx} @ {capture_rate}Hz")
        
        frames = capture_rate * chunk_duration
        
        # We use a loop of sd.rec instead of an InputStream callback for simplicity and reliability with PortAudio
        while not stop_event.is_set():
            audio = sd.rec(
                frames=frames,
                samplerate=capture_rate,
                channels=config.CHANNELS,
                dtype="float32",
                device=device_idx,
            )
            sd.wait()
            
            if stop_event.is_set():
                break

            chunk = audio.flatten() if audio.ndim > 1 else audio
            chunk = _resample(chunk, capture_rate, TARGET_SAMPLE_RATE)
            out_queue.put((chunk, speaker_label))
            
    except Exception as e:
        print(f"[Audio] Error in {speaker_label} thread: {e}")


def capture_audio_chunks(chunk_duration: int = 3):
    """
    Generator that yields (audio_chunk, speaker_label) tuples by pulling
    from two parallel recording threads (Local Mic and Remote Cable).
    """
    list_audio_devices()

    # 1. Resolve Local Mic
    local_idx = config.LOCAL_AUDIO_DEVICE_INDEX
    if local_idx == -1:
        # Try to find a Realtek or default mic
        found = _find_shared_mode_device("Realtek")
        local_idx = found if found is not None else sd.default.device[0]
        print(f"[Audio] Auto-selected Local Mic index: {local_idx}")

    # 2. Resolve Remote Cable
    remote_idx = config.REMOTE_AUDIO_DEVICE_INDEX
    if remote_idx == -1:
        found = _find_shared_mode_device("CABLE Output")
        remote_idx = found if found is not None else sd.default.device[0]
        print(f"[Audio] Auto-selected Remote Cable index: {remote_idx}")

    # Start multi-threaded capture
    chunk_queue = queue.Queue()
    stop_event = threading.Event()

    t1 = threading.Thread(target=_record_stream_worker, args=(local_idx, "Speaker 1", chunk_duration, chunk_queue, stop_event))
    t2 = threading.Thread(target=_record_stream_worker, args=(remote_idx, "Speaker 2", chunk_duration, chunk_queue, stop_event))
    
    t1.start()
    t2.start()

    try:
        while True:
            # Block until a chunk is ready from either thread
            chunk, speaker_label = chunk_queue.get()
            yield chunk, speaker_label
    except GeneratorExit:
        # Fired when the generator is closed (e.g., meeting stopped)
        stop_event.set()
        t1.join(timeout=2)
        t2.join(timeout=2)
