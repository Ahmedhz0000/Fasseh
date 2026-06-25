import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MeetingService } from '../../services/meeting.service';
import { Meeting } from '../../models/meeting.model';

@Component({
  selector: 'app-meeting-history',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './meeting-history.component.html',
  styleUrl: './meeting-history.component.css'
})
export class MeetingHistoryComponent implements OnInit {
  meetings: Meeting[] = [];
  isLoading = true;
  errorMessage = '';

  constructor(private meetingService: MeetingService) {}

  ngOnInit(): void {
    this.fetchMeetings();
  }

  fetchMeetings(): void {
    this.isLoading = true;
    this.meetingService.getAllMeetings().subscribe({
      next: (data) => {
        // Sort meetings: Active first, then by date descending
        this.meetings = data.sort((a, b) => {
          if (a.status === 'ACTIVE' && b.status !== 'ACTIVE') return -1;
          if (a.status !== 'ACTIVE' && b.status === 'ACTIVE') return 1;
          return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
        });
        this.isLoading = false;
      },
      error: (err) => {
        console.error('[MeetingHistory] Error loading meetings', err);
        this.errorMessage = 'Failed to load historical meeting sessions. Please verify the backend is running.';
        this.isLoading = false;
      }
    });
  }

  getDuration(meeting: Meeting): string {
    if (!meeting.startedAt) return '00:00:00';
    const start = new Date(meeting.startedAt).getTime();
    const end = meeting.endedAt ? new Date(meeting.endedAt).getTime() : new Date().getTime();
    const diffMs = end - start;
    if (diffMs < 0) return '00:00:00';
    
    const diffSecs = Math.floor(diffMs / 1000);
    const hrs = Math.floor(diffSecs / 3600).toString().padStart(2, '0');
    const mins = Math.floor((diffSecs % 3600) / 60).toString().padStart(2, '0');
    const secs = (diffSecs % 60).toString().padStart(2, '0');
    return `${hrs}:${mins}:${secs}`;
  }

  deleteMeeting(id: number): void {
    if (confirm('Are you sure you want to delete this meeting? This action cannot be undone.')) {
      this.meetingService.deleteMeeting(id).subscribe({
        next: () => {
          this.meetings = this.meetings.filter(m => m.id !== id);
        },
        error: (err) => {
          console.error('[MeetingHistory] Error deleting meeting', err);
          alert('Failed to delete the meeting.');
        }
      });
    }
  }
}
