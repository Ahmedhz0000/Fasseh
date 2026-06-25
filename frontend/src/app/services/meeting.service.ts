import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Meeting } from '../models/meeting.model';
import { TranscriptLine } from '../models/transcript-line.model';
import { Summary } from '../models/summary.model';

@Injectable({
  providedIn: 'root'
})
export class MeetingService {
  private apiUrl = `${environment.apiUrl}/meetings`;

  constructor(private http: HttpClient) {}

  getAllMeetings(): Observable<Meeting[]> {
    return this.http.get<Meeting[]>(this.apiUrl);
  }

  getMeetingById(id: number): Observable<Meeting> {
    return this.http.get<Meeting>(`${this.apiUrl}/${id}`);
  }

  getTranscript(id: number | string): Observable<TranscriptLine[]> {
    return this.http.get<TranscriptLine[]>(`${this.apiUrl}/${id}/transcript`);
  }

  endMeeting(id: number | string): Observable<Meeting> {
    return this.http.patch<Meeting>(`${this.apiUrl}/${id}/end`, {});
  }

  getSummary(id: number | string): Observable<Summary> {
    return this.http.get<Summary>(`${this.apiUrl}/${id}/summary`);
  }

  createMeeting(title: string): Observable<Meeting> {
    return this.http.post<Meeting>(this.apiUrl, { title });
  }

  deleteMeeting(id: number | string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }

  ingestTranscriptLine(line: TranscriptLine): Observable<string> {
    return this.http.post(`${environment.apiUrl}/ingest/transcript`, line, {
      headers: { 'X-API-Key': 'transcription-service-api-key-secure-12345' },
      responseType: 'text'
    });
  }
}
