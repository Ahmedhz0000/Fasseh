import { Component, OnInit, OnDestroy, ViewChild, ElementRef, AfterViewChecked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { WebSocketService } from '../../services/websocket.service';
import { MeetingService } from '../../services/meeting.service';
import { environment } from '../../../environments/environment';

/**
 * Transcript line model – includes optional language and confidence for UI display.
 */
export interface TranscriptLine {
  text: string;
  timestamp: string;
  speaker: string;
  language?: string;
  confidence?: number;
}

@Component({
  selector: 'app-live-transcription',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './live-transcription.component.html',
  styleUrl: './live-transcription.component.css'
})
export class LiveTranscriptionComponent implements OnInit, OnDestroy, AfterViewChecked {
  @ViewChild('scrollContainer') private scrollContainer!: ElementRef;

  // ---------------------------------------------------------------------
  // Core UI state
  // ---------------------------------------------------------------------
  meetingId = environment.defaultMeetingId;
  meetingTitle = 'Live Session';
  transcriptLines: TranscriptLine[] = [];
  isConnected = false;
  isRecording = false;
  isEnding = false;

  // ---------------------------------------------------------------------
  // Configuration controls
  // ---------------------------------------------------------------------
  selectedLanguage = 'auto';
  selectedChunkDuration = 3;
  pythonServiceOnline = false;

  // ---------------------------------------------------------------------
  // Meeting management UI helpers
  // ---------------------------------------------------------------------
  newMeetingTitle = '';
  availableMeetings: any[] = [];
  meetingDuration = '00:00:00';

  // ---------------------------------------------------------------------
  // Internal utilities
  // ---------------------------------------------------------------------
  private healthInterval: any;
  private timerInterval: any;
  private secondsElapsed = 0;
  private shouldScrollToBottom = true;
  private mediaRecorder: any = null;
  private audioStream: MediaStream | null = null;

  constructor(
    private http: HttpClient,
    private wsService: WebSocketService,
    private meetingService: MeetingService,
    private router: Router
  ) {}

  // ---------------------------------------------------------------------
  // Angular lifecycle hooks
  // ---------------------------------------------------------------------
  ngOnInit(): void {
    this.loadAvailableMeetings();
    this.checkPythonHealth();
    this.healthInterval = setInterval(() => this.checkPythonHealth(), 5000);
  }

  ngOnDestroy(): void {
    // Clean up all resources when the component is destroyed
    this.cleanupRecording();
    clearInterval(this.healthInterval);
    clearInterval(this.timerInterval);
    if (this.isConnected) {
      this.wsService.disconnect();
    }
  }

  ngAfterViewChecked(): void {
    this.scrollToBottom();
  }



  // ---------------------------------------------------------------------
  // Meeting UI helpers
  // ---------------------------------------------------------------------
  loadAvailableMeetings(): void {
    // The service offers getAllMeetings – use it to populate the drop‑down.
    this.meetingService.getAllMeetings().subscribe({
      next: (data: any) => (this.availableMeetings = data.filter((m: any) => m.status === 'ACTIVE')),
      error: (err: any) => console.error('[LiveTranscription] Failed to load meetings', err)
    });
  }

  /**
   * Handles the meeting‑switch control (ngModelChange) in the template.
   */
  changeMeeting(newId: string): void {
    if (this.meetingId === newId || !newId) return;
    this.meetingId = newId;
    // Reset UI state when switching meetings.
    this.transcriptLines = [];
    this.secondsElapsed = 0;
    this.meetingDuration = '00:00:00';
    this.shouldScrollToBottom = true;
    // If we are currently recording, re‑establish the WebSocket for the new ID.
    if (this.isRecording) {
      this.wsService.disconnect();
      this.initializeWebSocket();
    }
    // Load the meeting title for the new ID.
    const numericId = Number(newId);
    if (!isNaN(numericId)) {
      this.meetingService.getMeetingById(numericId).subscribe({
        next: (m: any) => (this.meetingTitle = m.title)
      });
    } else {
      this.meetingTitle = 'Live Session';
    }
  }

  /**
   * Creates a brand‑new meeting on the backend.
   */
  onCreateMeetingSubmit(): void {
    if (!this.newMeetingTitle?.trim()) return;
    this.meetingService.createMeeting(this.newMeetingTitle.trim()).subscribe({
      next: (meeting: any) => {
        this.newMeetingTitle = '';
        this.meetingTitle = meeting.title;
        this.changeMeeting(meeting.id.toString());
        this.loadAvailableMeetings();
      },
      error: (err: any) => console.error('[LiveTranscription] Failed to create meeting', err)
    });
  }

  // ---------------------------------------------------------------------
  // Recording workflow
  // ---------------------------------------------------------------------
  startRecording(): void {
    if (this.isRecording) return;

    navigator.mediaDevices
      .getUserMedia({ audio: true })
      .then((stream) => {
        this.audioStream = stream;
        this.isRecording = true;
        this.secondsElapsed = 0;
        this.startTimer();
        this.initializeWebSocket();

        const startUrl = `http://localhost:8080/api/auth/transcribe/start/${this.meetingId}?language=${this.selectedLanguage}&chunk_duration=${this.selectedChunkDuration}`;
        this.http.post(startUrl, {}).subscribe({
          next: () => console.log('[LiveTranscription] Backend transcription started'),
          error: (err) => console.error('[LiveTranscription] Backend start error', err)
        });
      })
      .catch((err) => console.error('[LiveTranscription] Mic access denied', err));
  }

  private initializeWebSocket(): void {
    // WebSocketService already parses the STOMP frame and emits a TranscriptLine object.
    // Do NOT call JSON.parse(msg.body) — msg IS the parsed object.
    this.wsService.connect(this.meetingId).subscribe({
      next: (msg: TranscriptLine) => {
        this.transcriptLines.push(msg);
        this.shouldScrollToBottom = true;
      },
      error: (err) => console.error('[LiveTranscription] WebSocket error', err)
    });
    this.isConnected = true;
  }

  endCurrentSession(): void {
    // 1. Freeze the stopwatch immediately — before any async work —
    //    so the displayed time is the exact final elapsed value.
    clearInterval(this.timerInterval);

    this.cleanupRecording();

    const stopUrl = `http://localhost:8080/api/auth/transcribe/stop/${this.meetingId}`;
    this.http.post(stopUrl, {}).subscribe({
      next: () => {
        console.log('[LiveTranscription] Python recording stopped cleanly');

        // The meeting is already marked COMPLETED by the backend's AuthController.stopTranscription().
        // No need to send a redundant PATCH request from the frontend.

        this.wsService.disconnect();
        this.isEnding = true;
        this.isRecording = false;
        this.isConnected = false;

        setTimeout(() => {
          this.isEnding = false;
          this.transcriptLines = [];
          this.meetingDuration = '00:00:00';
          this.secondsElapsed = 0;
          
          // Automatically navigate to the generated AI summary page
          this.router.navigate(['/history/meeting', this.meetingId]);
        }, 800);
      },
      error: (err) => {
        console.error('[LiveTranscription] Error sending stop command:', err);
        // We do not send a redundant PATCH request here anymore.
        // The backend AuthController or the Python worker handle state.
        this.wsService.disconnect();
        this.isRecording = false;
        this.isConnected = false;
      }
    });
  }

  private cleanupRecording(): void {
    if (this.mediaRecorder && this.mediaRecorder.state !== 'inactive') {
      this.mediaRecorder.stop();
    }
    if (this.audioStream) {
      this.audioStream.getTracks().forEach((track) => track.stop());
      this.audioStream = null;
    }
  }

  private startTimer(): void {
    clearInterval(this.timerInterval);
    this.timerInterval = setInterval(() => {
      this.secondsElapsed++;
      const hrs = Math.floor(this.secondsElapsed / 3600)
        .toString()
        .padStart(2, '0');
      const mins = Math.floor((this.secondsElapsed % 3600) / 60)
        .toString()
        .padStart(2, '0');
      const secs = (this.secondsElapsed % 60).toString().padStart(2, '0');
      this.meetingDuration = `${hrs}:${mins}:${secs}`;
    }, 1000);
  }

  // ---------------------------------------------------------------------
  // Mock / testing helpers – matches the original template name.
  // ---------------------------------------------------------------------
  insertMockSubtitle(): void {
    const mockLine: TranscriptLine = {
      text: 'This is a mocked live subtitle processing line.',
      timestamp: new Date().toISOString(),
      speaker: 'Speaker 1'
    };
    this.transcriptLines.push(mockLine);
    this.shouldScrollToBottom = true;
  }

  // ---------------------------------------------------------------------
  // Health check
  // ---------------------------------------------------------------------
  checkPythonHealth(): void {
    this.http.get('http://localhost:8000/health', { responseType: 'text' }).subscribe({
      next: () => (this.pythonServiceOnline = true),
      error: () => (this.pythonServiceOnline = false)
    });
  }

  // ---------------------------------------------------------------------
  // UI utilities
  // ---------------------------------------------------------------------
  private scrollToBottom(): void {
    if (this.shouldScrollToBottom && this.scrollContainer) {
      try {
        this.scrollContainer.nativeElement.scrollTop = this.scrollContainer.nativeElement.scrollHeight;
      } catch (e) {
        // silent fail – not critical
      }
    }
  }
}
