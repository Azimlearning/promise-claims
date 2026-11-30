package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import java.util.List;
import org.springframework.stereotype.Component;

/** Builds the API form of a claim. Lane A adds information items here. */
@Component
public class ClaimViews {

    private final PromiseReader promises;

    public ClaimViews(PromiseReader promises) {
        this.promises = promises;
    }

    public ClaimView view(Claim claim, CurrentUser viewer) {
        return ClaimView.of(claim, viewer, List.of(), promises.shown(claim.id()));
    }
}
