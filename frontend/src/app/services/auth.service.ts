import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, BehaviorSubject } from 'rxjs';
import { tap } from 'rxjs/operators';
import { environment } from '../../environments/environment';

export interface UserSession {
  id: number;
  email: String;
  displayName: string;
  token: string;
}

@Injectable({
  providedIn: 'root'
})
export class AuthService {
  private apiUrl = `${environment.apiUrl}/auth`;
  private currentUserSubject = new BehaviorSubject<UserSession | null>(null);

  constructor(private http: HttpClient) {
    // Restore session on application load
    const savedSession = localStorage.getItem('fasseh_session');
    if (savedSession) {
      try {
        this.currentUserSubject.next(JSON.parse(savedSession));
      } catch (e) {
        localStorage.removeItem('fasseh_session');
      }
    }
  }

  get currentUser$(): Observable<UserSession | null> {
    return this.currentUserSubject.asObservable();
  }

  get currentUserValue(): UserSession | null {
    return this.currentUserSubject.value;
  }

  isLoggedIn(): boolean {
    return !!this.currentUserValue;
  }

  register(email: string, password: string, displayName: string): Observable<UserSession> {
    return this.http.post<UserSession>(`${this.apiUrl}/register`, { email, password, displayName }).pipe(
      tap(session => this.setSession(session))
    );
  }

  login(email: string, password: string): Observable<UserSession> {
    return this.http.post<UserSession>(`${this.apiUrl}/login`, { email, password }).pipe(
      tap(session => this.setSession(session))
    );
  }

  logout(): void {
    localStorage.removeItem('fasseh_session');
    this.currentUserSubject.next(null);
  }

  private setSession(session: UserSession): void {
    localStorage.setItem('fasseh_session', JSON.stringify(session));
    this.currentUserSubject.next(session);
  }
}
