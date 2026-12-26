package android.telecom;

import android.os.Bundle;

import java.util.List;

public class PhoneAccount {
    public static final int CAPABILITY_SELF_MANAGED = 2048;
    public static final String SCHEME_TEL = "tel";
    public static final String EXTRA_ADD_SELF_MANAGED_CALLS_TO_INCALLSERVICE =
        "android.telecom.extra.ADD_SELF_MANAGED_CALLS_TO_INCALLSERVICE";

    public static Builder builder(PhoneAccountHandle handle, CharSequence label) {
        return new Builder();
    }

    public static class Builder {
        public Builder setCapabilities(int capabilities) {
            return this;
        }

        public Builder setSupportedUriSchemes(List<String> schemes) {
            return this;
        }

        public Builder setExtras(Bundle extras) {
            return this;
        }

        public PhoneAccount build() {
            return new PhoneAccount();
        }
    }
}
