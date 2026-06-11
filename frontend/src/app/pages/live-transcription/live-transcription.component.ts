import { Component, OnInit, OnDestroy, ViewChild, ElementRef, AfterViewChecked } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpClient } from '@angular/common/http';
import { WebSocketService } from '../../services/websocket.service';
import { MeetingService } from '../../services/meeting.service';
import { TranscriptLine } from '../../models/transcript-line.model';
import { environment } from '../../../environments/environment';
import { Subscription } from 'rxjs';

/**
 * Live Transcription Component.
 * 
 * Standalone page component that connects to the real-time meeting transcription pipeline.
 * Displays live scrolling subtitles, active speakers, meeting duration, and metadata.
 * 
 * Recording is NOT started automatically. The user must click "Start Recording"
 * to initiate the WebSocket connection and audio capture pipeline.
 */
@Component({
  selector: 'app-live-transcription',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './live-transcription.component.html',
  styleUrl: './live-transcription.component.css'
})
export class LiveTranscriptionComponent implements OnInit, OnDestroy, AfterViewChecked {
  @ViewChild('scrollContainer') private scrollContainer!: ElementRef;

  // State Management
  meetingId = environment.defaultMeetingId;
  meetingTitle = 'Weekly Engineering Sync-Up';
  transcriptLines: TranscriptLine[] = [];
  isConnected = false;
  isRecording = false;
  isEnding = false;

  // Custom meeting creator state
  newMeetingTitle = '';
  availableMeetings: any[] = [];

  // Timer metadata
  meetingDuration = '00:00:00';
  private timerInterval: any;
  private secondsElapsed = 0;

  // Subscriptions
  private wsSubscription?: Subscription;
  private statusSubscription?: Subscription;

  // Behavior helper
  private shouldScrollToBottom = true;

  constructor(
    private http: HttpClient,
    private wsService: WebSocketService,
    private meetingService: MeetingService,
    private router: Router
  ) { }

  ngOnInit(): void {
    // Do NOT auto-start recording — wait for user to click "Start Recording"
    this.loadAvailableMeetings();
  }

  ngAfterViewChecked(): void {
    this.scrollToBottom();
  }

  ngOnDestroy(): void {
    if (this.wsSubscription) {
      this.wsSubscription.unsubscribe();
    }
    if (this.statusSubscription) {
      this.statusSubscription.unsubscribe();
    }
    this.wsService.disconnect();
    clearInterval(this.timerInterval);
  }

  /**
   * Monitor and load all ACTIVE meetings for the dropdown list.
   */
  loadAvailableMeetings(): void {
    this.meetingService.getAllMeetings().subscribe({
      next: (data) => {
        this.availableMeetings = data.filter(m => m.status === 'ACTIVE');
      },
      error: (err) => console.error('[LiveTranscription] Failed to load active sessions', err)
    });
  }

  /**
   * Starts the recording session — connects to WebSocket and starts the timer.
   * Called when the user clicks "Start Recording".
   */
  startRecording(): void {
    if (this.isRecording) return;

    this.isRecording = true;
    this.secondsElapsed = 0;
    this.meetingDuration = '00:00:00';
    this.startTimer();
    this.initializeConnection();
    // 🚀 AUTOMATION: Tell continuous Python API to start recording this real ID!
    this.http.post(`http://localhost:8000/api/transcribe/start/${this.meetingId}`, {})
      .subscribe({
        next: (res) => console.log('[Angular] Python mic stream activated:', res),
        error: (err) => console.error('[Angular] Python service offline or error:', err)
      });
  }

  /**
   * Stops the recording session — disconnects WebSocket and stops the timer.
   * The transcript is preserved in memory for review.
   * Called when the user clicks "Stop Recording".
   */
  stopRecording(): void {
    if (!this.isRecording) return;

    this.isRecording = false;
    clearInterval(this.timerInterval);

    if (this.wsSubscription) {
      this.wsSubscription.unsubscribe();
      this.wsSubscription = undefined;
    }
    if (this.statusSubscription) {
      this.statusSubscription.unsubscribe();
      this.statusSubscription = undefined;
    }
    this.wsService.disconnect();
    this.isConnected = false;
  }

  /**
   * Initializes the WebSocket connection and subscribes to the streams.
   */
  private initializeConnection(): void {
    // Monitor connection status
    this.statusSubscription = this.wsService.connectionStatus.subscribe(status => {
      this.isConnected = status;
    });

    // Connect to meeting channel
    this.wsSubscription = this.wsService.connect(this.meetingId).subscribe({
      next: (line: TranscriptLine) => {
        this.transcriptLines.push(line);
        this.shouldScrollToBottom = true;
      },
      error: (err) => {
        console.error('[LiveTranscription] WebSocket subscription error', err);
      }
    });

    // Populate initial lines if meeting already exists in DB
    const numId = Number(this.meetingId);
    if (!isNaN(numId)) {
      this.meetingService.getTranscript(numId).subscribe({
        next: (lines) => {
          this.transcriptLines = lines;
          this.shouldScrollToBottom = true;
        }
      });
    }
  }

  /**
   * Dynamically switch subscription channels.
   */
  changeMeeting(newId: string): void {
    if (this.meetingId === newId || !newId) return;
    console.log(`[LiveTranscription] Switching to meeting ID: ${newId}`);

    this.meetingId = newId;

    // If currently recording, re-establish connection for new meeting
    if (this.isRecording) {
      // Disconnect active websocket subscription
      if (this.wsSubscription) {
        this.wsSubscription.unsubscribe();
      }

      // Reset components states
      this.transcriptLines = [];
      this.secondsElapsed = 0;
      this.meetingDuration = '00:00:00';
      this.shouldScrollToBottom = true;

      // Re-establish connection for new ID
      this.wsSubscription = this.wsService.connect(this.meetingId).subscribe({
        next: (line: TranscriptLine) => {
          this.transcriptLines.push(line);
          this.shouldScrollToBottom = true;
        },
        error: (err) => {
          console.error('[LiveTranscription] WebSocket switch subscription error', err);
        }
      });

      // Fetch existing lines
      const numId = Number(newId);
      if (!isNaN(numId)) {
        this.meetingService.getTranscript(numId).subscribe({
          next: (lines) => {
            this.transcriptLines = lines;
          }
        });
        // Resolve title
        this.meetingService.getMeetingById(numId).subscribe({
          next: (m) => this.meetingTitle = m.title
        });
      } else {
        this.meetingTitle = 'Weekly Engineering Sync-Up';
      }
    } else {
      // Not recording, just reset UI
      this.transcriptLines = [];
      this.secondsElapsed = 0;
      this.meetingDuration = '00:00:00';

      const numId = Number(newId);
      if (!isNaN(numId)) {
        this.meetingService.getMeetingById(numId).subscribe({
          next: (m) => this.meetingTitle = m.title
        });
      } else {
        this.meetingTitle = 'Weekly Engineering Sync-Up';
      }
    }
  }

  /**
   * Creates a new meeting session on the backend.
   */
  onCreateMeetingSubmit(): void {
    if (!this.newMeetingTitle || !this.newMeetingTitle.trim()) return;

    this.meetingService.createMeeting(this.newMeetingTitle.trim()).subscribe({
      next: (meeting) => {
        console.log('[LiveTranscription] Created new session:', meeting);
        this.newMeetingTitle = '';
        this.meetingTitle = meeting.title;
        this.changeMeeting(meeting.id.toString());
        this.loadAvailableMeetings();
      },
      error: (err) => console.error('[LiveTranscription] Failed to create new meeting session', err)
    });
  }

  /**
   * Signals backend to end session and triggers AI summary generator.
   */
  endActiveMeeting(): void {
    const numId = Number(this.meetingId);

    this.isEnding = true;
    this.isRecording = false;
    clearInterval(this.timerInterval); // Stop the timer immediately
    // 🚀 AUTOMATION: Tell Python to completely stop mic capture right now
    this.http.post('http://localhost:8000/api/transcribe/stop', {})
      .subscribe({
        next: (res) => console.log('[Angular] Python mic stream stopped:', res),
        error: (err) => console.error('[Angular] Failed to stop Python stream:', err)
      });

    if (isNaN(numId)) {
      // It's the demo-meeting-1 default channel.
      // End meeting 1 directly as per the implementation plan.
      console.log(`[LiveTranscription] Ending default demo meeting session: ID 1`);
      this.meetingService.endMeeting(1).subscribe({
        next: () => {
          this.wsService.disconnect();
          this.router.navigate(['/meetings', 1]);
        },
        error: (err) => {
          console.error('[LiveTranscription] Failed to end default demo meeting session 1', err);
          this.isEnding = false;
          this.isRecording = true;
          this.startTimer(); // Resume timer
        }
      });
      return;
    }

    console.log(`[LiveTranscription] Ending meeting ID: ${numId}`);

    this.meetingService.endMeeting(numId).subscribe({
      next: () => {
        this.wsService.disconnect();
        // Redirect to meeting detail intelligence page
        this.router.navigate(['/meetings', numId]);
      },
      error: (err) => {
        console.error('[LiveTranscription] Failed to end meeting session', err);
        this.isEnding = false;
        this.isRecording = true;
        this.startTimer(); // Resume timer
      }
    });
  }

  /**
   * Force container to scroll to bottom when new transcripts arrive.
   */
  private scrollToBottom(): void {
    if (this.shouldScrollToBottom && this.scrollContainer) {
      try {
        const element = this.scrollContainer.nativeElement;
        element.scrollTop = element.scrollHeight;
        this.shouldScrollToBottom = false; // reset flag
      } catch (err) {
        console.error('[LiveTranscription] Scroll failed', err);
      }
    }
  }

  /**
   * Keep track of meeting duration (Mock timer).
   */
  private startTimer(): void {
    this.timerInterval = setInterval(() => {
      this.secondsElapsed++;
      const hrs = Math.floor(this.secondsElapsed / 3600).toString().padStart(2, '0');
      const mins = Math.floor((this.secondsElapsed % 3600) / 60).toString().padStart(2, '0');
      const secs = (this.secondsElapsed % 60).toString().padStart(2, '0');
      this.meetingDuration = `${hrs}:${mins}:${secs}`;
    }, 1000);
  }

  /**
   * Trigger mock data insertion for manual testing when python service isn't broadcasting.
   */
  insertMockSubtitle(): void {
    const mockPhrases = [
      "Welcome back everyone. Let's start the design review.",
      "Are we confident that Faster-Whisper base is fast enough?",
      "Yes, local tests on Windows show sub-500ms latency.",
      "Excellent. I want the database structure to be normalized for scaling.",
      "Phase 2 will introduce meeting entities and flyway schemas.",
      "Sounds like a plan! Let's get the Angular front-end polished first."
    ];
    const speakers = ["Alex (Product)", "Sarah (Tech Lead)", "Alex (Product)", "James (Database)", "Sarah (Tech Lead)", "James (Database)"];
    const randomIndex = Math.floor(Math.random() * mockPhrases.length);

    const mockLine: TranscriptLine = {
      meetingId: this.meetingId,
      text: mockPhrases[randomIndex],
      speaker: speakers[randomIndex],
      timestamp: new Date().toISOString(),
      language: 'en',
      confidence: 0.95 + Math.random() * 0.05
    };

    this.meetingService.ingestTranscriptLine(mockLine).subscribe({
      next: (res) => console.log('[LiveTranscription] Mock line ingested:', res),
      error: (err) => {
        console.error('[LiveTranscription] Failed to ingest mock line', err);
        // Fallback to local push if ingest fails
        this.transcriptLines.push(mockLine);
        this.shouldScrollToBottom = true;
      }
    });
  }
}
export default LiveTranscriptionComponent;
