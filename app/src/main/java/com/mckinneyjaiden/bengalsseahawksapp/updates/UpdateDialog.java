package com.mckinneyjaiden.bengalsseahawksapp.updates;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.DialogFragment;
import androidx.lifecycle.ViewModelProvider;

import com.mckinneyjaiden.bengalsseahawksapp.BuildConfig;
import com.mckinneyjaiden.bengalsseahawksapp.R;

public final class UpdateDialog extends DialogFragment {
    private UpdateModel model;

    @NonNull @Override public Dialog onCreateDialog(Bundle state) {
        model = new ViewModelProvider(this).get(UpdateModel.class);
        model.status.observe(this, this::render);
        return new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.update_title, BuildConfig.VERSION_NAME))
                .setMessage(R.string.update_checking)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.update_download, null).create();
    }

    @Override public void onResume() {
        super.onResume();
        render(model.status.getValue());
    }

    private void render(int status) {
        AlertDialog dialog = (AlertDialog) getDialog();
        if (dialog == null || !dialog.isShowing()) return;
        Button action = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        action.setVisibility(View.GONE);
        dialog.setMessage(status == R.string.update_found
                ? getString(status, model.release.code) : getString(status));
        if (status == R.string.update_found) {
            action.setVisibility(View.VISIBLE);
            action.setOnClickListener(v -> model.download());
        } else if (status == R.string.update_ready) {
            Context context = requireContext();
            boolean allowed = Build.VERSION.SDK_INT < 26 || context.getPackageManager().canRequestPackageInstalls();
            if (!allowed) dialog.setMessage(getString(R.string.update_permission));
            action.setText(allowed ? R.string.update_install : R.string.update_settings);
            action.setVisibility(View.VISIBLE);
            action.setOnClickListener(v -> {
                try {
                    if (!allowed && Build.VERSION.SDK_INT >= 26) {
                        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + context.getPackageName())));
                    } else {
                        Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".updates", model.apk);
                        startActivity(new Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                        dismiss();
                    }
                } catch (RuntimeException unavailable) {
                    dialog.setMessage(getString(R.string.update_blocked));
                }
            });
        }
    }
}
