package com.promise.core.approvals;

import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimChangeHook;
import com.promise.core.claims.ClaimStatus;
import org.springframework.stereotype.Component;

/** Once a claim is agreed or closed there is nothing left to approve. */
@Component
class ApprovalCanceller implements ClaimChangeHook {

    private final Approvals approvals;

    ApprovalCanceller(Approvals approvals) {
        this.approvals = approvals;
    }

    @Override
    public void onChange(Change change) {
        Claim claim = change.after();
        if (claim.status() == ClaimStatus.ACCEPTED || claim.status().isClosed()) {
            approvals.cancelPending(claim.id(), change.at());
        }
    }
}
