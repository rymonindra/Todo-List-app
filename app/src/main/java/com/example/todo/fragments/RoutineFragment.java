package com.example.todo.fragments;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;

import com.example.todo.R;
import com.example.todo.adapters.RoutineAdapter;
import com.example.todo.db.Db;
import com.example.todo.models.Routine;
import com.example.todo.reminders.RoutineScheduler;
import com.example.todo.ui.SpaceItemDecoration;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.*;

public class RoutineFragment extends Fragment {

    private androidx.recyclerview.widget.RecyclerView rv;
    private FloatingActionButton fab;
    private ProgressBar progress;
    private TextView tvProgress, tvHeader;
    private RoutineAdapter adapter;

    private int todayDOW, todayEpoch;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_routine, container, false);
        rv = v.findViewById(R.id.rvRoutine);
        fab = v.findViewById(R.id.fabAddRoutine);
        progress = v.findViewById(R.id.progress);
        tvProgress = v.findViewById(R.id.tvProgress);
        tvHeader = v.findViewById(R.id.tvHeader);

        // Grid: 2 columns portrait, 3 landscape
        int span = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 3 : 2;
        rv.setLayoutManager(new GridLayoutManager(requireContext(), span));
        int spacing = (int) (8 * getResources().getDisplayMetrics().density);
        rv.addItemDecoration(new SpaceItemDecoration(spacing));

        Calendar c = Calendar.getInstance();
        todayDOW = c.get(Calendar.DAY_OF_WEEK);
        todayEpoch = (int) Math.floor(System.currentTimeMillis() / 86_400_000d);

        adapter = new RoutineAdapter(new RoutineAdapter.Listener() {
            @Override public void onChecked(Routine r, boolean checked) {
                r.lastDoneEpoch = checked ? todayEpoch : null;
                Db.get(requireContext()).updateRoutineAsync(r, RoutineFragment.this::load);
            }
            @Override public void onEdit(Routine r) { showAddEditDialog(r); }
            @Override public void onLongPress(Routine r) {
                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Delete routine?")
                        .setMessage(r.title)
                        .setPositiveButton("Delete", (d,w)->{
                            RoutineScheduler.cancel(requireContext(), r);
                            Db.get(requireContext()).deleteRoutineAsync(r.id, RoutineFragment.this::load);
                        })
                        .setNegativeButton("Cancel", null).show();
            }
        });
        rv.setAdapter(adapter);

        fab.setOnClickListener(v1 -> showAddEditDialog(null));

        tvHeader.setText("Daily Routine (" + dayName(todayDOW) + ")");
        load();
        return v;
    }

    private void load() {
        // IMPORTANT: Only routines are loaded here (no tasks at all)
        Db.get(requireContext()).getRoutinesAsync(all -> requireActivity().runOnUiThread(() -> {
            adapter.submit(all);             // Show ALL routines in the grid
            updateProgress(filterToday(all)); // Progress counts today's routines only
        }));
    }

    private List<Routine> filterToday(List<Routine> all) {
        List<Routine> today = new ArrayList<>();
        if (all != null) for (Routine r : all) if (runsToday(r.daysMask, todayDOW)) today.add(r);
        return today;
    }

    private void updateProgress(List<Routine> list) {
        int total = list.size(), done = 0;
        for (Routine r : list) if (r.lastDoneEpoch != null && r.lastDoneEpoch == todayEpoch) done++;
        tvProgress.setText(done + "/" + total);
        progress.setMax(100);
        progress.setProgress(total == 0 ? 0 : (int) Math.round(100.0 * done / total));
    }

    private void showAddEditDialog(@Nullable Routine existing) {
        View view = getLayoutInflater().inflate(R.layout.dialog_add_routine, null);
        EditText etTitle = view.findViewById(R.id.etTitle);

        // --- 1. SETUP THE CATEGORY DROPDOWN ---
        AutoCompleteTextView etCategory = view.findViewById(R.id.etCategory);
        String[] categories = getResources().getStringArray(R.array.routine_categories);
        ArrayAdapter<String> categoryAdapter = new ArrayAdapter<>(requireContext(), android.R.layout.simple_dropdown_item_1line, categories);
        etCategory.setAdapter(categoryAdapter);
        // ------------------------------------

        EditText etTime = view.findViewById(R.id.etTime);
        CheckBox dMon = view.findViewById(R.id.dMon), dTue = view.findViewById(R.id.dTue),
                dWed = view.findViewById(R.id.dWed), dThu = view.findViewById(R.id.dThu),
                dFri = view.findViewById(R.id.dFri), dSat = view.findViewById(R.id.dSat),
                dSun = view.findViewById(R.id.dSun);
        com.google.android.material.checkbox.MaterialCheckBox cbReminder = view.findViewById(R.id.cbReminder);

        final int[] timeMinutes = {9 * 60};
        etTime.setText(fmtTime(timeMinutes[0]));
        etTime.setOnClickListener(v -> {
            int h = timeMinutes[0] / 60, m = timeMinutes[0] % 60;
            new TimePickerDialog(requireContext(), (vv, hh, mm) -> {
                timeMinutes[0] = hh * 60 + mm;
                etTime.setText(fmtTime(timeMinutes[0]));
            }, h, m, DateFormat.is24HourFormat(requireContext())).show();
        });

        if (existing != null) {
            etTitle.setText(existing.title);

            // --- 2. SET THE DROPDOWN VALUE WHEN EDITING ---
            // The 'false' parameter prevents the dropdown from showing automatically
            etCategory.setText(existing.category, false);
            // ---------------------------------------------

            timeMinutes[0] = existing.timeMinutes;
            etTime.setText(fmtTime(existing.timeMinutes));
            cbReminder.setChecked(existing.remind);
            setMaskChecks(existing.daysMask, dSun,dMon,dTue,dWed,dThu,dFri,dSat);
        } else {
            // Pre-check today's day so new routines are immediately relevant
            setMaskChecks(1 << ((todayDOW + 6) % 7), dSun,dMon,dTue,dWed,dThu,dFri,dSat);
            cbReminder.setChecked(false);
        }

        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Add routine" : "Edit routine")
                .setView(view)
                .setPositiveButton("Save", (d,w)->{
                    String title = txt(etTitle); if (title.isEmpty()) return;

                    // --- 3. GET THE SELECTED CATEGORY FROM THE DROPDOWN ---
                    String category = txt(etCategory);
                    // --------------------------------------------------

                    int mask = makeMask(dSun.isChecked(), dMon.isChecked(), dTue.isChecked(), dWed.isChecked(), dThu.isChecked(), dFri.isChecked(), dSat.isChecked());
                    boolean remind = cbReminder.isChecked();

                    if (existing == null) {
                        Routine r = new Routine();
                        r.title = title;
                        r.category = category; // Save the selected category
                        r.daysMask = mask;
                        r.timeMinutes = timeMinutes[0];
                        r.remind = remind;
                        r.createdAt = System.currentTimeMillis();
                        r.lastDoneEpoch = null;
                        Db.get(requireContext()).insertRoutineAsync(r, () -> {
                            if (remind) RoutineScheduler.schedule(requireContext(), r);
                            load();
                        });
                    } else {
                        existing.title = title;
                        existing.category = category; // Save the updated category
                        existing.daysMask = mask;
                        existing.timeMinutes = timeMinutes[0];
                        existing.remind = remind;
                        Db.get(requireContext()).updateRoutineAsync(existing, () -> {
                            RoutineScheduler.cancel(requireContext(), existing);
                            if (remind) RoutineScheduler.schedule(requireContext(), existing);
                            load();
                        });
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }


    // Helpers
    private void setMaskChecks(int mask, CheckBox sun, CheckBox mon, CheckBox tue, CheckBox wed, CheckBox thu, CheckBox fri, CheckBox sat) {
        sun.setChecked((mask & (1 << 0)) != 0);
        mon.setChecked((mask & (1 << 1)) != 0);
        tue.setChecked((mask & (1 << 2)) != 0);
        wed.setChecked((mask & (1 << 3)) != 0);
        thu.setChecked((mask & (1 << 4)) != 0);
        fri.setChecked((mask & (1 << 5)) != 0);
        sat.setChecked((mask & (1 << 6)) != 0);
    }
    private int makeMask(boolean sun, boolean mon, boolean tue, boolean wed, boolean thu, boolean fri, boolean sat) {
        int m = 0;
        if (sun) m |= 1 << 0; if (mon) m |= 1 << 1; if (tue) m |= 1 << 2; if (wed) m |= 1 << 3;
        if (thu) m |= 1 << 4; if (fri) m |= 1 << 5; if (sat) m |= 1 << 6;
        return m;
    }
    private boolean runsToday(int mask, int dow) { int bit = (dow + 6) % 7; return ((mask >> bit) & 1) == 1; }


    private String fmtTime(int minutes) {
        int h = minutes / 60;
        int m = minutes % 60;
        String am_pm = (h < 12) ? "AM" : "PM";

        int displayHour = h % 12;
        if (displayHour == 0) { // For 12 AM (midnight) and 12 PM (noon)
            displayHour = 12;
        }

        return String.format(java.util.Locale.US, "%d:%02d %s", displayHour, m, am_pm);
    }

    private String dayName(int dow) { String[] d={"Sun","Mon","Tue","Wed","Thu","Fri","Sat"}; return d[(dow+6)%7]; }
    private String txt(EditText et){ return et.getText()==null ? "" : et.getText().toString().trim(); }
}