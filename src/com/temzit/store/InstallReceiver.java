package com.temzit.store;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

/** Android tells us here whether the install it showed was accepted. */
public class InstallReceiver extends BroadcastReceiver {

    public static final String ACTION = "com.temzit.store.INSTALL_RESULT";

    @Override
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1);
        String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        boolean ok = status == PackageInstaller.STATUS_SUCCESS;
        Updater.deliver(ok, message == null ? "" : message);
    }
}
