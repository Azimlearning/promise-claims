package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import org.springframework.stereotype.Component;

/** Builds the API form of a claim. */
@Component
public class ClaimViews {

    private final PromiseReader promises;
    private final InfoItems items;

    ClaimViews(PromiseReader promises, InfoItems items) {
        this.promises = promises;
        this.items = items;
    }

    public ClaimView view(Claim claim, CurrentUser viewer) {
        return ClaimView.of(claim, viewer, items.forClaim(claim.id()), promises.shown(claim.id()));
    }
}
