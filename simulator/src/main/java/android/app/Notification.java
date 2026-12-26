package android.app;

import android.content.Context;
import android.graphics.drawable.Icon;

/** Only the text matters here, everything else is accepted and dropped. */
public class Notification {
    public static final String CATEGORY_CALL = "call";

    CharSequence text;

    public static class Action {
        public static class Builder {
            public Builder(Icon icon, CharSequence title, PendingIntent intent) {}

            public Action build() {
                return new Action();
            }
        }
    }

    public static class Style {}

    public static class BigTextStyle extends Style {
        public BigTextStyle bigText(CharSequence text) {
            return this;
        }
    }

    public static class Builder {
        private final Notification result = new Notification();

        public Builder(Context context, String channel) {}

        public Builder setContentText(CharSequence text) {
            result.text = text;
            return this;
        }

        public Builder setContentTitle(CharSequence title) {
            return this;
        }

        public Builder setSmallIcon(int icon) {
            return this;
        }

        public Builder setStyle(Style style) {
            return this;
        }

        public Builder setContentIntent(PendingIntent intent) {
            return this;
        }

        public Builder setAutoCancel(boolean on) {
            return this;
        }

        public Builder setOngoing(boolean on) {
            return this;
        }

        public Builder setCategory(String category) {
            return this;
        }

        public Builder addAction(Action action) {
            return this;
        }

        public Notification build() {
            return result;
        }
    }
}
