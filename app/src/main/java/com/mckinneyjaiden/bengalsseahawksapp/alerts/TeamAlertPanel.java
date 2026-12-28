package com.mckinneyjaiden.bengalsseahawksapp.alerts;

import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.mckinneyjaiden.bengalsseahawksapp.R;
import com.mckinneyjaiden.bengalsseahawksapp.model.BreakingNews.Category;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;
import com.mckinneyjaiden.bengalsseahawksapp.model.TeamAlerts;

import java.util.ArrayList;
import java.util.Date;
import java.util.TimeZone;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Set;

/** One independent, unsaved draft per team until the parent dialog applies both. */
final class TeamAlertPanel {
    private final View root;
    private final Spinner mode;
    private final Button expand;
    private final CheckBox quiet;
    private final CheckBox override;
    private final EnumMap<Category, CheckBox> categories = new EnumMap<>(Category.class);
    private int start;
    private int end;
    private boolean expanded;
    private TimePickerDialog picker;
    private boolean pickingStart;
    private Bundle pendingPicker;

    TeamAlertPanel(LinearLayout parent, Team team, TeamAlerts initial, Bundle draft) {
        Context context = parent.getContext();
        root = LayoutInflater.from(context).inflate(R.layout.team_alerts, parent, false);
        // The panels reuse XML IDs, so save drafts under separate team keys.
        root.setSaveFromParentEnabled(false);
        parent.addView(root);
        TextView label = root.findViewById(R.id.team_label);
        label.setText(context.getString(R.string.team_alerts, team.getDisplayName()));
        mode = root.findViewById(R.id.team_mode);
        mode.setId(View.generateViewId());
        label.setLabelFor(mode.getId());
        mode.setSelection(draft == null ? initial.mode.ordinal() : draft.getInt("mode"));
        expand = root.findViewById(R.id.show_options);
        quiet = root.findViewById(R.id.quiet);
        override = root.findViewById(R.id.allow_breaking);
        start = draft == null ? initial.start : draft.getInt("start");
        end = draft == null ? initial.end : draft.getInt("end");
        quiet.setChecked(draft == null ? initial.quiet : draft.getBoolean("quiet"));
        override.setChecked(draft == null ? initial.allowBreaking : draft.getBoolean("override"));
        if (draft != null) {
            pickingStart = draft.getBoolean("pickingStart");
            pendingPicker = draft.getBundle("picker");
        }
        expanded = draft != null && draft.getBoolean("expanded");
        Set<String> excluded = draft == null ? initial.excluded
                : new HashSet<>(draft.getStringArrayList("excluded"));
        LinearLayout list = root.findViewById(R.id.category_list);
        for (Category category : Category.values()) {
            if (category == Category.NONE) continue;
            CheckBox box = new CheckBox(context);
            box.setText(labelFor(category));
            box.setMinHeight(Math.round(48 * context.getResources().getDisplayMetrics().density));
            box.setChecked(!excluded.contains(category.name()));
            list.addView(box);
            categories.put(category, box);
        }
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) {}
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                update();
            }
        });
        expand.setOnClickListener(v -> {
            expanded = !expanded;
            update();
        });
        quiet.setOnCheckedChangeListener((button, checked) -> update());
        root.findViewById(R.id.start_time).setOnClickListener(v -> chooseTime(true));
        root.findViewById(R.id.end_time).setOnClickListener(v -> chooseTime(false));
        update();
    }

    private static int labelFor(Category category) {
        switch (category) {
            case TRADE: return R.string.alert_trade;
            case SIGNING: return R.string.alert_signing;
            case EXTENSION: return R.string.alert_extension;
            case RELEASE: return R.string.alert_release;
            case RETIREMENT: return R.string.alert_retirement;
            case SEASON_ENDING_INJURY: return R.string.alert_injury;
            case COACH_HIRE: return R.string.alert_hire;
            case COACH_FIRING: return R.string.alert_firing;
            case QB_CHANGE: return R.string.alert_qb;
            case DRAFT_PICK: return R.string.alert_draft;
            default: throw new IllegalArgumentException(category.name());
        }
    }

    private void chooseTime(boolean from) {
        pickingStart = from;
        int minutes = from ? start : end;
        Context context = root.getContext();
        picker = new TimePickerDialog(context, (view, hour, minute) -> {
            if (from) start = hour * 60 + minute;
            else end = hour * 60 + minute;
            update();
        }, minutes / 60, minutes % 60, DateFormat.is24HourFormat(context));
        if (pendingPicker != null) {
            picker.onRestoreInstanceState(pendingPicker);
            pendingPicker = null;
        }
        if (!picker.isShowing()) picker.show();
    }

    void restorePicker() {
        if (pendingPicker != null) chooseTime(pickingStart);
    }

    void close() {
        if (picker != null) picker.dismiss();
    }

    private void showTime(int id, int format, int minutes) {
        // Format the chosen wall time independently of daylight-saving gaps.
        java.text.DateFormat clock = DateFormat.getTimeFormat(root.getContext());
        clock.setTimeZone(TimeZone.getTimeZone("UTC"));
        String text = clock.format(new Date(minutes * 60_000L));
        ((Button) root.findViewById(id)).setText(root.getContext().getString(format, text));
    }

    void setActive(boolean active) {
        mode.setEnabled(active);
        update();
    }

    private void update() {
        boolean enabled = mode.isEnabled() && mode.getSelectedItemPosition() > 0;
        expand.setVisibility(enabled ? View.VISIBLE : View.GONE);
        expand.setText(expanded ? R.string.hide_options : R.string.show_options);
        root.findViewById(R.id.details).setVisibility(enabled && expanded ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.quiet_options).setVisibility(quiet.isChecked() ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.time_error).setVisibility(start == end ? View.VISIBLE : View.GONE);
        showTime(R.id.start_time, R.string.quiet_from, start);
        showTime(R.id.end_time, R.string.quiet_until, end);
    }

    boolean valid() {
        if (!mode.isEnabled() || mode.getSelectedItemPosition() == 0 || !quiet.isChecked() || start != end) {
            return true;
        }
        expanded = true;
        update();
        root.findViewById(R.id.start_time).requestFocusFromTouch();
        return false;
    }

    TeamAlerts value() {
        Set<String> excluded = new HashSet<>();
        categories.forEach((category, box) -> {
            if (!box.isChecked()) excluded.add(category.name());
        });
        return new TeamAlerts(TeamAlerts.Mode.values()[mode.getSelectedItemPosition()], excluded,
                quiet.isChecked(), start, end, override.isChecked());
    }

    Bundle save() {
        Bundle draft = new Bundle();
        draft.putInt("mode", mode.getSelectedItemPosition());
        draft.putStringArrayList("excluded", new ArrayList<>(value().excluded));
        draft.putBoolean("expanded", expanded);
        draft.putBoolean("quiet", quiet.isChecked());
        draft.putInt("start", start);
        draft.putInt("end", end);
        draft.putBoolean("override", override.isChecked());
        if (picker != null && picker.isShowing()) {
            draft.putBoolean("pickingStart", pickingStart);
            draft.putBundle("picker", picker.onSaveInstanceState());
        }
        return draft;
    }
}
