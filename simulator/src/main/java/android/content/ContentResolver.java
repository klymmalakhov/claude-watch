package android.content;

import android.net.Uri;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.OutputStream;

import sim.Sim;

/** Downloads end up in the test's temporary folder. */
public class ContentResolver {
    public Uri insert(Uri table, ContentValues values) {
        return Uri.parse("content:" + values.getAsString(MediaStore.MediaColumns.DISPLAY_NAME));
    }

    public OutputStream openOutputStream(Uri uri) throws FileNotFoundException {
        String name = uri.getSchemeSpecificPart();
        Sim.log("file " + name);
        return new FileOutputStream(new File(Sim.dir, name));
    }
}
