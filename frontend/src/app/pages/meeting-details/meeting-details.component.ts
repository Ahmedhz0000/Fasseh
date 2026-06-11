import { Component, OnInit, Input } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MeetingService } from '../../services/meeting.service';
import { Meeting } from '../../models/meeting.model';
import { TranscriptLine } from '../../models/transcript-line.model';
import { Summary } from '../../models/summary.model';

@Component({
  selector: 'app-meeting-details',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './meeting-details.component.html',
  styleUrl: './meeting-details.component.css'
})
export class MeetingDetailsComponent implements OnInit {
  @Input() id!: string; // Route parameter bound via input binding

  meeting?: Meeting;
  transcriptLines: TranscriptLine[] = [];
  summary?: Summary;

  activeTab: 'transcript' | 'summary' = 'summary';

  // Loading States
  isLoadingMeeting = true;
  isLoadingTranscript = true;
  isLoadingSummary = true;

  // Errors
  errorMsg = '';
  summaryError = false;

  constructor(private meetingService: MeetingService) {}

  ngOnInit(): void {
    if (this.id) {
      this.loadMeetingData();
    } else {
      this.errorMsg = 'Invalid Meeting ID';
      this.isLoadingMeeting = false;
      this.isLoadingTranscript = false;
      this.isLoadingSummary = false;
    }
  }

  loadMeetingData(): void {
    const meetingIdNum = Number(this.id);
    if (isNaN(meetingIdNum)) {
      this.errorMsg = `Invalid Meeting ID format: "${this.id}"`;
      this.isLoadingMeeting = false;
      this.isLoadingTranscript = false;
      this.isLoadingSummary = false;
      return;
    }

    // Load Metadata
    this.meetingService.getMeetingById(meetingIdNum).subscribe({
      next: (m) => {
        this.meeting = m;
        this.isLoadingMeeting = false;

        // If the meeting is COMPLETED, default to Summary tab. If ACTIVE, default to Transcript.
        this.activeTab = m.status === 'COMPLETED' ? 'summary' : 'transcript';
      },
      error: (err) => {
        console.error('[MeetingDetails] Error loading meeting info', err);
        this.errorMsg = 'Could not retrieve meeting data. Verify connection.';
        this.isLoadingMeeting = false;
      }
    });

    // Load Transcript Lines
    this.meetingService.getTranscript(this.id).subscribe({
      next: (lines) => {
        this.transcriptLines = lines;
        this.isLoadingTranscript = false;
      },
      error: (err) => {
        console.error('[MeetingDetails] Error loading transcript lines', err);
        this.isLoadingTranscript = false;
      }
    });

    // Load AI Summary
    this.meetingService.getSummary(this.id).subscribe({
      next: (sum) => {
        this.summary = sum;
        this.isLoadingSummary = false;
        this.summaryError = false;
      },
      error: (err) => {
        console.warn('[MeetingDetails] Summary not found or error loading summary', err);
        this.isLoadingSummary = false;
        this.summaryError = true; // Signals summary is not yet generated
      }
    });
  }

  getDuration(): string {
    if (!this.meeting || !this.meeting.startedAt) return '00:00:00';
    const start = new Date(this.meeting.startedAt).getTime();
    const end = this.meeting.endedAt ? new Date(this.meeting.endedAt).getTime() : new Date().getTime();
    const diffMs = end - start;
    if (diffMs < 0) return '00:00:00';
    
    const diffSecs = Math.floor(diffMs / 1000);
    const hrs = Math.floor(diffSecs / 3600).toString().padStart(2, '0');
    const mins = Math.floor((diffSecs % 3600) / 60).toString().padStart(2, '0');
    const secs = (diffSecs % 60).toString().padStart(2, '0');
    return `${hrs}:${mins}:${secs}`;
  }

  /**
   * Helper to parse new-line separated bullets into arrays.
   */
  parseBullets(bulletStr?: string): string[] {
    if (!bulletStr) return [];
    return bulletStr.split('\n')
      .map(line => line.replace(/^[•\-\*]\s*/, '').trim())
      .filter(line => line.length > 0);
  }

  switchTab(tab: 'transcript' | 'summary'): void {
    this.activeTab = tab;
  }
}
