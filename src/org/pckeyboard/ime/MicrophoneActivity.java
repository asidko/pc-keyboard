// PC Keyboard. GPL v3, see LICENSE.
package org.pckeyboard.ime;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

/** Nothing but Android's question about the microphone: a keyboard cannot ask it by itself. */
public final class MicrophoneActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) requestPermissions(new String[] {Manifest.permission.RECORD_AUDIO}, 1);
    }

    @Override public void onRequestPermissionsResult(int request, String[] names, int[] results) {
        if (results.length > 0) {  // else it was interrupted
            if (results[0] == PackageManager.PERMISSION_GRANTED) KeyboardService.microphoneAllowed();
            else if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
                // Android does not ask again after two refusals.
                Toast.makeText(this, R.string.voice_denied, Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
            }
        }
        finish();
    }
}
