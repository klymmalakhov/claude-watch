package android.util;

import java.io.PrintWriter;
import java.io.StringWriter;

public class Log {
    public static int i(String tag, String message) {
        return 0;
    }

    public static int w(String tag, String message) {
        return 0;
    }

    public static int w(String tag, String message, Throwable e) {
        return 0;
    }

    public static String getStackTraceString(Throwable e) {
        StringWriter out = new StringWriter();
        e.printStackTrace(new PrintWriter(out));
        return out.toString();
    }
}
