/** Hand-written from contracts/openapi-core.yaml and contracts/openapi-insights.yaml. Nothing is added here. */

export type Role = 'CLAIMANT' | 'OFFICER' | 'MANAGER';
export type Line = 'MOTOR' | 'PROPERTY';
export type ClaimStatus =
  | 'REPORTED'
  | 'UNDER_REVIEW'
  | 'INFO_REQUESTED'
  | 'PENDING_APPROVAL'
  | 'OFFERED'
  | 'ACCEPTED'
  | 'SETTLED'
  | 'REJECTED'
  | 'WITHDRAWN';
export type PromiseType =
  | 'ACKNOWLEDGE'
  | 'CHASE_INFO'
  | 'ASSIGN_ASSESSOR'
  | 'ASSESS'
  | 'STATUS_UPDATE'
  | 'DECIDE'
  | 'PAY'
  | 'PROVIDE_INFO';
/** MISSED: still unkept when it fell away (D-24). CANCELLED: it fell away before it was due. */
export type PromiseOutcome = 'OPEN' | 'KEPT' | 'KEPT_LATE' | 'MISSED' | 'CANCELLED';
export type QueueKind = 'SUGGESTED' | 'OPEN' | 'MINE';

/** The amount stays a string from the server to the screen. It is never turned into a number. */
export interface Money {
  amount: string;
  currency: string;
}

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  accessToken: string;
  expiresAt: string;
  userId: string;
  displayName: string;
  role: Role;
  market?: string | null;
}

export interface Policy {
  policyId: string;
  policyNumber: string;
  line: Line;
  market: string;
  coverFrom: string;
  coverTo: string;
  limit: Money;
}

export interface ReportClaim {
  policyId: string;
  incidentDate: string;
  location: string;
  description: string;
}

export interface Claim {
  claimId: string;
  claimNumber: string;
  version: number;
  status: ClaimStatus;
  market: string;
  line: Line;
  incidentDate: string;
  location: string;
  description: string;
  reportedAt: string;
  officerName?: string | null;
  reserve?: Money | null;
  offer?: Money | null;
  infoItems?: InfoItem[];
  promises: ClaimPromise[];
  clocks: Clocks;
}

export interface ClaimPage {
  items: Claim[];
  page: number;
  size: number;
  total: number;
}

/** The contract calls this Promise; renamed so it does not hide the JavaScript Promise. */
export interface ClaimPromise {
  promiseId: string;
  type: PromiseType;
  owedBy: 'INSURER' | 'CLAIMANT';
  openedAt: string;
  dueAt: string;
  closedAt?: string | null;
  outcome: PromiseOutcome;
  overdue: boolean;
  ruleId: string;
  ruleVersion: number;
  ruleSource?: string;
}

export interface Clocks {
  notifiedAt: string;
  stageStartedAt: string;
  stageRestarts: number;
  lastRestartReason?: string | null;
}

export interface InfoItem {
  itemId: string;
  label: string;
  whyNeeded: string;
  answer?: string | null;
}

export interface TimelineEntry {
  at: string;
  action: string;
  actorName?: string;
  fromStatus?: string | null;
  toStatus: string;
  reason?: string | null;
}

export interface QueueItem {
  claimId: string;
  claimNumber: string;
  version: number;
  status: ClaimStatus;
  line: Line;
  kind: QueueKind;
  reasons: string[];
  nextPromise?: ClaimPromise | null;
}

/** An officer in the manager's market, for reassignment. */
export interface Officer {
  officerId: string;
  displayName: string;
  lines: Line[];
  authorityLimit: Money;
}

export interface Approval {
  approvalId: string;
  claimId: string;
  claimNumber: string;
  claimVersion: number;
  subject: 'RESERVE' | 'SETTLEMENT';
  amount: Money;
  requestedBy: string;
  requestedAt: string;
  reason: string;
}

export interface VersionOnly {
  expectedVersion: number;
}

export interface WithReason extends VersionOnly {
  reason: string;
}

export interface AmountWithReason extends WithReason {
  amount: string;
}

export interface InfoRequestItem {
  label: string;
  whyNeeded: string;
}

export interface InfoRequestCommand extends WithReason {
  items: InfoRequestItem[];
}

export interface InfoAnswer {
  itemId: string;
  answer: string;
}

export interface InfoAnswers extends VersionOnly {
  answers: InfoAnswer[];
}

export interface OfferDecision extends VersionOnly {
  accepted: boolean;
  reason?: string | null;
}

export interface Reassignment extends WithReason {
  officerId: string;
}

export interface ApprovalDecision extends VersionOnly {
  approved: boolean;
  reason?: string | null;
}

export interface Problem {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  instance?: string;
  code?: string;
  correlationId?: string;
}

// Insights

export interface Report<Row> {
  /** Time of the newest event applied; null if none. */
  asOf: string | null;
  rows: Row[];
}

export interface ExposureRow {
  market: string;
  line: string;
  currency: string;
  openClaims: number;
  exposure: string;
}

export interface WorkloadRow {
  officerId: string | null;
  openClaims: number;
  overduePromises: number;
  /** Insurer promises recorded as MISSED on this officer's claims, open or closed (D-24). */
  missedPromises: number;
  stageRestarts: number;
}

export interface RiskRow {
  claimId: string;
  claimNumber: string;
  officerId?: string | null;
  type: string;
  dueAt: string;
  overdue: boolean;
}
