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
import android.widget.LinearLayout;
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
import com.mckinneyjaiden.bengalsseahawksapp.model.TeamAlerts;

import java.util.Collections;

public class AlertDialogFragment extends DialogFragment {
    private static final int[] MINUTES = {0, 15, 30, 60};
    private TeamAlertPanel cin;
    private TeamAlertPanel sea;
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
        if (cin != null && sea != null) {
            out.putBundle("cin", cin.save());
            out.putBundle("sea", sea.save());
        }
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
        LinearLayout panels = view.findViewById(R.id.team_options);
        cin = new TeamAlertPanel(panels, Team.BENGALS, TeamAlerts.read(prefs.getAll(), Team.BENGALS),
                saved == null ? null : saved.getBundle("cin"));
        sea = new TeamAlertPanel(panels, Team.SEAHAWKS, TeamAlerts.read(prefs.getAll(), Team.SEAHAWKS),
                saved == null ? null : saved.getBundle("sea"));
        CheckBox push = view.findViewById(R.id.push_enabled);
        push.setVisibility(PushRegistration.AVAILABLE ? View.VISIBLE : View.GONE);
        push.setChecked(prefs.getBoolean(NewsWorker.PUSH, false));
        int minutes = prefs.getInt(NewsWorker.MINUTES, 0);
        for (int i = 0; i < MINUTES.length; i++) {
            if (minutes == MINUTES[i]) interval.setSelection(i);
        }
        interval.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) {}
            @Override public void onItemSelected(AdapterView<?> parent, View v, int index, long id) {
                cin.setActive(index != 0);
                sea.setActive(index != 0);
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
                if (selected != 0 && (!cin.valid() || !sea.valid())) return;
                TeamAlerts bengals = cin.value();
                TeamAlerts seahawks = sea.value();
                NewsWorker.configure(requireContext(), selected, bengals, seahawks,
                        PushRegistration.AVAILABLE && push.isChecked());
                if (selected != 0 && (bengals.mode != TeamAlerts.Mode.OFF
                        || seahawks.mode != TeamAlerts.Mode.OFF)) request(false);
                else {
                    testing = false;
                    finishAction(true);
                }
            });
        });
        return dialog;
    }

    @Override public void onDestroyView() {
        if (cin != null) cin.close();
        if (sea != null) sea.close();
        super.onDestroyView();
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
        cin.restorePicker();
        sea.restorePicker();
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
            TeamAlertPanel panel = team == Team.BENGALS ? cin : sea;
            boolean posted = granted && NewsAlerts.post(requireContext(), team, Collections.emptyList(),
                    panel.value().mode == TeamAlerts.Mode.BREAKING);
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
