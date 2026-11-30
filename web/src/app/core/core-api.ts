import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AmountWithReason, Approval, ApprovalDecision, Claim, ClaimPage, ClaimStatus, InfoAnswers, InfoRequestCommand, LoginRequest,
  LoginResponse, OfferDecision, Officer, Policy, QueueItem, Reassignment, ReportClaim, TimelineEntry, VersionOnly, WithReason,
} from './api-types';

/** One method per operation in contracts/openapi-core.yaml. */
@Injectable({ providedIn: 'root' })
export class CoreApi {
  private readonly http = inject(HttpClient);

  login(body: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/auth/login', body);
  }

  listMyPolicies(): Observable<Policy[]> {
    return this.http.get<Policy[]>('/api/policies');
  }

  reportClaim(idempotencyKey: string, body: ReportClaim): Observable<Claim> {
    const headers = new HttpHeaders({ 'Idempotency-Key': idempotencyKey });
    return this.http.post<Claim>('/api/claims', body, { headers });
  }

  listClaims(page: number, status?: ClaimStatus): Observable<ClaimPage> {
    let params = new HttpParams().set('page', page).set('size', 20);
    if (status) {
      params = params.set('status', status);
    }
    return this.http.get<ClaimPage>('/api/claims', { params });
  }

  getClaim(claimId: string): Observable<Claim> {
    return this.http.get<Claim>(this.claimUrl(claimId));
  }

  getTimeline(claimId: string): Observable<TimelineEntry[]> {
    return this.http.get<TimelineEntry[]>(`${this.claimUrl(claimId)}/timeline`);
  }

  withdrawClaim(claimId: string, body: WithReason): Observable<Claim> {
    return this.command(claimId, 'withdrawal', body);
  }

  answerInfoRequest(claimId: string, body: InfoAnswers): Observable<Claim> {
    return this.command(claimId, 'info-responses', body);
  }

  decideOffer(claimId: string, body: OfferDecision): Observable<Claim> {
    return this.command(claimId, 'offer-decision', body);
  }

  getQueue(): Observable<QueueItem[]> {
    return this.http.get<QueueItem[]>('/api/queue');
  }

  acceptAssignment(claimId: string, body: VersionOnly): Observable<Claim> {
    return this.command(claimId, 'assignment/acceptance', body);
  }

  declineAssignment(claimId: string, body: WithReason): Observable<Claim> {
    return this.command(claimId, 'assignment/decline', body);
  }

  requestInfo(claimId: string, body: InfoRequestCommand): Observable<Claim> {
    return this.command(claimId, 'info-requests', body);
  }

  confirmDocumentsComplete(claimId: string, body: VersionOnly): Observable<Claim> {
    return this.command(claimId, 'documents-complete', body);
  }

  recordAssessment(claimId: string, body: AmountWithReason): Observable<Claim> {
    return this.command(claimId, 'assessment', body);
  }

  recordStatusUpdate(claimId: string, body: WithReason): Observable<Claim> {
    return this.command(claimId, 'status-updates', body);
  }

  changeReserve(claimId: string, body: AmountWithReason): Observable<Claim> {
    return this.command(claimId, 'reserve', body);
  }

  makeOffer(claimId: string, body: AmountWithReason): Observable<Claim> {
    return this.command(claimId, 'offers', body);
  }

  rejectClaim(claimId: string, body: WithReason): Observable<Claim> {
    return this.command(claimId, 'rejection', body);
  }

  recordPayment(claimId: string, body: VersionOnly): Observable<Claim> {
    return this.command(claimId, 'payment', body);
  }

  reassignClaim(claimId: string, body: Reassignment): Observable<Claim> {
    return this.command(claimId, 'reassignment', body);
  }

  listOfficers(): Observable<Officer[]> {
    return this.http.get<Officer[]>('/api/officers');
  }

  listApprovals(): Observable<Approval[]> {
    return this.http.get<Approval[]>('/api/approvals');
  }

  decideApproval(approvalId: string, body: ApprovalDecision): Observable<Claim> {
    return this.http.post<Claim>(`/api/approvals/${encodeURIComponent(approvalId)}/decision`, body);
  }

  private command(claimId: string, name: string, body: VersionOnly): Observable<Claim> {
    return this.http.post<Claim>(`${this.claimUrl(claimId)}/${name}`, body);
  }

  private claimUrl(claimId: string): string {
    return `/api/claims/${encodeURIComponent(claimId)}`;
  }
}
