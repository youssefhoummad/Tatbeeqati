package com.temzit.store;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/**
 * Android's installer reports here: first that it is waiting for him, then how it ended.
 * The broadcast comes through a PendingIntent this app created, so it needs no export.
 */
public class InstallReceiver extends BroadcastReceiver {

    public static final String ACTION = "com.temzit.store.INSTALL_STATUS";
    /** The session this answer belongs to, so it reaches the screen that opened it. */
    public static final String EXTRA_SESSION = "session";

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        int session = intent.getIntExtra(EXTRA_SESSION, -1);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = confirmIntent(intent);
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                } catch (Exception ignored) {
                }
            }
            Updater.deliverStatus(session, status, null);
            return;
        }
        Updater.deliverStatus(session, status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
    }

    @SuppressWarnings("deprecation")
    private static Intent confirmIntent(Intent intent) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        }
        return (Intent) intent.getParcelableExtra(Intent.EXTRA_INTENT);
    }
}
