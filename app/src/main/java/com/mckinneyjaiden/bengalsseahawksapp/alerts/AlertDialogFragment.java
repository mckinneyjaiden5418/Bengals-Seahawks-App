package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CheckBox;
import android.widget.Spinner;
import android.widget.Toast;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import java.util.Collections;

public class AlertDialogFragment extends DialogFragment {
    private static final int[] MINUTES = {0, 15, 30, 60};
    private boolean testing;
    private String blocked;
    private final ActivityResultLauncher<String> permission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> finishAction(granted));

    public static AlertDialogFragment forTeam(Team team) {
        Bundle args = new Bundle();
        args.putString("team", team.name());
        AlertDialogFragment fragment = new AlertDialogFragment();
        fragment.setArguments(args);
        return fragment;
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("testing", testing);
        out.putString("blocked", blocked);
    }

    @NonNull @Override public Dialog onCreateDialog(Bundle saved) {
        testing = saved != null && saved.getBoolean("testing");
        View view = getLayoutInflater().inflate(R.layout.dialog_alerts, null);
        SharedPreferences prefs = NewsWorker.prefs(requireContext());
        blocked = saved == null ? null : saved.getString("blocked");
        view.findViewById(R.id.notification_settings).setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + requireContext().getPackageName()));
            startActivity(intent);
        });
        showBlocked(view);
        Spinner interval = view.findViewById(R.id.interval);
        CheckBox cin = view.findViewById(R.id.notify_bengals);
        CheckBox only = view.findViewById(R.id.breaking_only);
        only.setChecked(prefs.getBoolean(NewsWorker.ONLY_BREAKING, false));
        CheckBox push = view.findViewById(R.id.push_enabled);
        push.setVisibility(PushRegistration.AVAILABLE ? View.VISIBLE : View.GONE);
        push.setChecked(prefs.getBoolean(NewsWorker.PUSH, false));
        CheckBox sea = view.findViewById(R.id.notify_seahawks);
        int minutes = prefs.getInt(NewsWorker.MINUTES, 0);
        for (int i = 0; i < MINUTES.length; i++) {
            if (minutes == MINUTES[i]) interval.setSelection(i);
        }
        cin.setChecked(prefs.contains(Team.BENGALS.name()));
        sea.setChecked(prefs.contains(Team.SEAHAWKS.name()));
        interval.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) {}
            @Override public void onItemSelected(AdapterView<?> parent, View v, int index, long id) {
                cin.setEnabled(index != 0);
                sea.setEnabled(index != 0);
                only.setEnabled(index != 0);
                push.setEnabled(index != 0);
            }
        });
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.alert_settings).setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setNeutralButton(R.string.test_alert, null)
                .setPositiveButton(R.string.apply, null).create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> request(true));
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int selected = MINUTES[interval.getSelectedItemPosition()];
                NewsWorker.configure(requireContext(), selected, cin.isChecked(), sea.isChecked(), only.isChecked(),
                        PushRegistration.AVAILABLE && push.isChecked());
                if (selected != 0 && (cin.isChecked() || sea.isChecked())) request(false);
                else {
                    testing = false;
                    finishAction(true);
                }
            });
        });
        return dialog;
    }

    private void request(boolean test) {
        testing = test;
        if (Build.VERSION.SDK_INT >= 33 && requireContext().checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.POST_NOTIFICATIONS);
        } else {
            finishAction(true);
        }
    }

    private void showBlocked(View root) {
        TextView reason = root.findViewById(R.id.blocked_reason);
        reason.setText(blocked);
        reason.setVisibility(blocked == null ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.notification_settings).setVisibility(blocked == null ? View.GONE : View.VISIBLE);
    }

    @Override public void onResume() {
        super.onResume();
        if (getDialog() == null) return;
        TextView status = requireDialog().findViewById(R.id.alert_status);
        status.setText(AlertStatus.summary(requireContext()));
        if (blocked != null) checkChannels();
    }

    private void checkChannels() {
        Team current = Team.valueOf(requireArguments().getString("team"));
        StringBuilder denied = new StringBuilder();
        for (Team team : Team.values()) {
            boolean relevant = testing ? team == current : NewsWorker.prefs(requireContext()).contains(team.name());
            if (relevant && !NewsAlerts.available(requireContext(), team)) {
                if (denied.length() > 0) denied.append(", ");
                denied.append(team.getDisplayName());
            }
        }
        updateWarning(denied);
    }

    private void updateWarning(StringBuilder denied) {
        blocked = denied.length() == 0 ? null : getString(R.string.alerts_blocked, denied.toString());
        showBlocked(requireDialog().getWindow().getDecorView());
    }

    private void finishAction(boolean granted) {
        if (!isAdded() || getDialog() == null) return;
        if (testing) {
            Team team = Team.valueOf(requireArguments().getString("team"));
            CheckBox only = requireDialog().findViewById(R.id.breaking_only);
            boolean posted = granted && NewsAlerts.post(requireContext(), team, Collections.emptyList(),
                    only.isChecked());
            updateWarning(new StringBuilder(posted ? "" : team.getDisplayName()));
        } else {
            checkChannels();
        }
        if (blocked == null && !testing) {
            Toast.makeText(requireContext(), R.string.alerts_saved, Toast.LENGTH_SHORT).show();
            dismiss();
        }
    }
}
