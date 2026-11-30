package com.promise.core.claims;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Request bodies used by more than one command. Every command names the version the caller last saw. */
public final class ClaimRequests {

    private ClaimRequests() {
    }

    public record VersionOnly(@NotNull @Min(1) Integer expectedVersion) {
    }

    public record WithReason(@NotNull @Min(1) Integer expectedVersion,
                             @NotBlank @Size(min = 3, max = 1000) String reason) {
    }

    public record AmountWithReason(@NotNull @Min(1) Integer expectedVersion,
                                   @NotNull @Pattern(regexp = "\\d{1,15}\\.\\d{2}") String amount,
                                   @NotBlank @Size(min = 3, max = 1000) String reason) {

        public BigDecimal money() {
            return new BigDecimal(amount);
        }
    }
}
