# Lane A: lifecycle, promises, approvals

**Owns:** `com.promise.core.claims`, new `com.promise.core.promises` and `com.promise.core.approvals`, `DemoData`, migrations V10 to V19, their tests. Not `assignment`, `insights/`, `web/`.

1. **Promise rules.** Tables `promise_rule` (id, market, line, type, working_days, version, effective_from, source) and `market_holiday`. Seed MY from PRD 4.1 (source like "BNM policy document 10.22 (demonstration)") and SG where the PRD gives a number ("GIA code (demonstration)"); otherwise a value with source "Demonstration value". The version effective at opening is stored and never changed. Saturday, Sunday and holidays are not working days; counting starts the day after opening; due at the end of that day in the market's time zone.
2. **PromiseLedger** implements `ClaimChangeHook`:
   - ACKNOWLEDGE opens on report, closes when the claim first becomes UNDER_REVIEW.
   - STATUS_UPDATE opens on report; recording an update closes it KEPT and opens the next.
   - INFO_REQUESTED opens CHASE_INFO (insurer) and PROVIDE_INFO (claimant, demo value 14). Answering closes both; a status update meanwhile closes CHASE_INFO.
   - Documents complete (checklist answered, or officer confirms) opens ASSIGN_ASSESSOR and ASSESS. The assigned officer is the in-house assessor, so ASSIGN_ASSESSOR closes when an officer is assigned.
   - A new info request cancels an open ASSESS. When answers arrive a new ASSESS opens and the stage clock restarts with a reason the claimant can see. The total clock and STATUS_UPDATE never restart.
   - Assessment closes ASSESS and opens DECIDE. An offer reaching the claimant, or rejection, closes DECIDE. A declined offer reopens it. Acceptance opens PAY; payment closes it.
   - Closed claims cancel what is still open. Closing after the due time is KEPT_LATE.
3. **Commands** through `ClaimCommands.execute`: withdrawal, info-responses (partial answers keep the state), offer-decision (decline needs a reason), info-requests, documents-complete, assessment, status-updates, reserve, offers, rejection, payment. **Reads:** claim list (paged, filtered, scoped), timeline (claimants never see reserve or internal approval entries), policies. Only the assigned officer may act (422 NOT_YOUR_CLAIM). An assessment must exist before an offer. An offer may not exceed the reserve (OFFER_ABOVE_RESERVE) or the policy limit.
4. **Approvals.** Officer limits from `staff_profile`. An offer above the limit moves to PENDING_APPROVAL; a reserve above it waits while the old reserve stays effective and the status does not change. A manager in the same market, not the requester, whose own limit covers it, decides with `expectedVersion`; refusal needs a reason; concurrent decisions: one wins. Withdrawal cancels pending approvals.
5. **DemoData:** omar limit 10000.00 with MOTOR and PROPERTY; mei 100000.00.

**Tests must cover:** weekends, holidays and month ends; pinned rule version after a newer one is added; both clocks on restart; KEPT against KEPT_LATE with a controllable clock; legal and illegal transitions over HTTP; authority at the limit and one cent above; self-approval; other market; racing approvals; exposure at each stage in the published event; every command writes exactly one audit and one outbox row; published promises match the shape of `contracts/examples/claim-event-with-promises.json`.
