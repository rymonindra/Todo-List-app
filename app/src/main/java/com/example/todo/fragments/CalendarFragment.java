package com.example.todo.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.ArrayAdapter;
import android.widget.CalendarView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.todo.R;
import com.example.todo.ToDoActivity;
import com.example.todo.adapters.TaskAdapter;
import com.example.todo.db.Db;
import com.example.todo.models.Task;
import com.example.todo.reminders.ReminderScheduler;
import com.example.todo.ui.SwipeDecorator;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.*;

public class CalendarFragment extends Fragment implements ToDoActivity.Searchable {

    private CalendarView calendarView;
    private androidx.recyclerview.widget.RecyclerView rv;
    private FloatingActionButton fab;
    private TaskAdapter adapter;
    private long selectedStart, selectedEnd;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_calendar, container, false);
        calendarView = v.findViewById(R.id.calendarView);
        rv = v.findViewById(R.id.rvDayTasks);
        fab = v.findViewById(R.id.fabAddDay);

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TaskAdapter(new TaskAdapter.Listener() {
            @Override public void onTaskChecked(Task t, boolean isChecked) {
                Db.get(requireContext()).updateTaskDoneAsync(t.id, isChecked, isChecked ? System.currentTimeMillis() : null, () -> {
                    if (isChecked) ReminderScheduler.cancel(requireContext(), t);
                    else if (t.remindAt != null) ReminderScheduler.schedule(requireContext(), t);
                    listenDay();
                });
            }
            @Override public void onTaskLongPressed(Task t) {
                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Delete task?").setMessage(t.title)
                        .setPositiveButton("Delete",(d,w)->{
                            ReminderScheduler.cancel(requireContext(), t);
                            //Db.get(requireContext()).deleteTaskAsync(t.id, this::listenDay);
                            Db.get(requireContext()).deleteTaskAsync(t.id, CalendarFragment.this::listenDay);
                        })
                        .setNegativeButton("Cancel", null).show();
            }
            @Override public void onTaskShare(Task t) {
                String body = "Task: " + t.title
                        + (t.category != null && !t.category.isEmpty() ? " (" + t.category + ")" : "")
                        + (t.dueAt > 0 ? "\nDue: " + fmt(t.dueAt) : "");
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, body);
                startActivity(Intent.createChooser(share, "Share task"));
            }
            @Override public void onTaskClick(Task t) { showTaskDialog(t, t.dueAt); }
        });
        rv.setAdapter(adapter);

        SwipeDecorator.attach(
                rv, false,
                new SwipeDecorator.Callbacks() {
                    @Override public boolean onMove(int from, int to) { return false; }
                    @Override public void onSwiped(int pos, boolean toRight) {
                        Task t = adapter.getItemAt(pos);
                        if (t == null) return;
                        if (toRight) {
                            boolean newDone = !t.done;
                            Db.get(requireContext()).updateTaskDoneAsync(t.id, newDone, newDone ? System.currentTimeMillis() : null, () -> {
                                if (newDone) ReminderScheduler.cancel(requireContext(), t);
                                else if (t.remindAt != null) ReminderScheduler.schedule(requireContext(), t);
                                listenDay();
                            });
                            adapter.notifyItemChanged(pos);
                        } else {
                            new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                    .setTitle("Delete task?").setMessage(t.title)
                                    .setPositiveButton("Delete", (d,w)->{
                                        ReminderScheduler.cancel(requireContext(), t);
                                        Db.get(requireContext()).deleteTaskAsync(t.id, CalendarFragment.this::listenDay);
                                    })
                                    .setNegativeButton("Cancel", (d,w)-> adapter.notifyItemChanged(pos))
                                    .show();
                        }
                    }
                },
                requireContext().getColor(R.color.swipe_complete),
                requireContext().getDrawable(android.R.drawable.checkbox_on_background),
                requireContext().getColor(R.color.swipe_delete),
                requireContext().getDrawable(android.R.drawable.ic_menu_delete)
        );

        // Default = today
        long[] r = dayRange(System.currentTimeMillis());
        selectedStart = r[0]; selectedEnd = r[1];

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            Calendar c = Calendar.getInstance();
            c.set(year, month, dayOfMonth, 0, 0, 0);
            c.set(Calendar.MILLISECOND, 0);
            long[] rr = dayRange(c.getTimeInMillis());
            selectedStart = rr[0]; selectedEnd = rr[1];
            listenDay();
        });

        fab.setOnClickListener(v1 -> {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(selectedStart);
            c.set(Calendar.HOUR_OF_DAY, 9);
            c.set(Calendar.MINUTE, 0);
            showTaskDialog(null, c.getTimeInMillis());
        });

        listenDay();
        return v;
    }

    private void listenDay() {
        // Load all tasks and build per-day occurrences for Daily/Weekly
        Db.get(requireContext()).getTasksAllAsync(all -> requireActivity().runOnUiThread(() -> {
            List<Task> list = buildOccurrencesForDay(all, selectedStart, selectedEnd);
            adapter.submit(list);
        }));
    }

    // Build the list of tasks that occur on the selected day:
    // - none: dueAt in [start,end)
    // - daily: selected day >= origin day, same time-of-day
    // - weekly: selected DOW == origin DOW, same time-of-day
    // - monthly: selected DOM == origin DOM, same time-of-day
    private List<Task> buildOccurrencesForDay(List<Task> all, long dayStart, long dayEnd) {
        List<Task> out = new ArrayList<>();
        if (all == null) return out;

        int selDow = dow(dayStart); // 1..7 (Calendar.SUNDAY..SATURDAY)
        int selDom = dom(dayStart); // 1..31
        int originDow;

        for (Task t : all) {
            if (t == null) continue;
            String rep = t.repeat != null ? t.repeat.toLowerCase(Locale.US) : "none";
            if ("none".equals(rep)) {
                if (t.dueAt >= dayStart && t.dueAt < dayEnd) out.add(t);
                continue;
            }

            // Time of day from origin dueAt
            int minutes = minutesFromMidnight(t.dueAt);
            long occTime = dayStart + minutes * 60L * 1000L;

            // Only show occurrences on/after the origin dueAt
            if (occTime < t.dueAt) continue;

            if ("daily".equals(rep)) {
                out.add(copyWithOccurrenceTime(t, occTime));
            } else if ("weekly".equals(rep)) {
                originDow = dow(t.dueAt);
                if (selDow == originDow) {
                    out.add(copyWithOccurrenceTime(t, occTime));
                }
            } else if ("monthly".equals(rep)) {
                int originDom = dom(t.dueAt);
                if (selDom == originDom) {
                    out.add(copyWithOccurrenceTime(t, occTime));
                }
            }
        }
        return out;
    }

    private Task copyWithOccurrenceTime(Task t, long occTime) {
        Task c = new Task();
        c.id = t.id;
        c.title = t.title;
        c.category = t.category;
        c.done = t.done;
        c.createdAt = t.createdAt;
        c.dueAt = occTime;          // show the occurrence time for this day
        c.remindAt = t.remindAt;    // leave as-is; scheduling stays tied to the original logic
        c.repeat = t.repeat;
        c.order = t.order;
        c.completedAt = t.completedAt;
        return c;
    }

    private int minutesFromMidnight(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    private int dow(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.DAY_OF_WEEK);
    }

    private int dom(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c.get(Calendar.DAY_OF_MONTH);
    }

    @Override public void onSearchQuery(String q) { if (adapter != null) adapter.setQuery(q); }

    // Existing add/edit dialog below (unchanged) -----------------------------
    private void showTaskDialog(@Nullable Task existing, long prefillDueAt) {
        View view = getLayoutInflater().inflate(R.layout.dialog_add_task, null);
        TextInputEditText etTitle = view.findViewById(R.id.etTitle);
        MaterialAutoCompleteTextView etCategory = view.findViewById(R.id.etCategory);
        TextInputEditText etDate = view.findViewById(R.id.etDate);
        TextInputEditText etTime = view.findViewById(R.id.etTime);
        MaterialCheckBox cbRem = view.findViewById(R.id.cbReminder);
        MaterialAutoCompleteTextView etRepeat = view.findViewById(R.id.etRepeat);

        String[] cats = {"Work","Personal","Shopping","Study","Others"};
        etCategory.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, cats));
        String[] reps = {"None","Daily","Weekly","Monthly"};
        etRepeat.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, reps));

        if (existing == null) {
            etDate.setText(fmtDate(prefillDueAt));
            etTime.setText(fmtTime(prefillDueAt));
            etRepeat.setText("None", false);
            cbRem.setChecked(false);
        } else {
            etTitle.setText(existing.title);
            etCategory.setText(existing.category, false);
            etDate.setText(fmtDate(existing.dueAt));
            etTime.setText(fmtTime(existing.dueAt));
            cbRem.setChecked(existing.remindAt != null);
            etRepeat.setText(displayRepeat(existing.repeat), false);
        }

        etDate.setOnClickListener(v -> pickDate(etDate, etTime));
        etTime.setOnClickListener(v -> pickTime(etDate, etTime));

        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Add task" : "Edit task")
                .setView(view)
                .setPositiveButton("Save", (d, w) -> {
                    String title = textOf(etTitle);
                    if (title.isEmpty()) { toast("Title required"); return; }
                    String category = textOf(etCategory);
                    long dueAt = parseDateTime(textOf(etDate), textOf(etTime));
                    if (dueAt == 0L) dueAt = prefillDueAt;
                    String repeat = mapRepeat(textOf(etRepeat));
                    boolean setRem = cbRem.isChecked();
                    Long remindAt = setRem ? dueAt : null;

                    if (existing == null) {
                        Task t = new Task();
                        t.title = title; t.category = category; t.done = false; t.createdAt = System.currentTimeMillis();
                        t.dueAt = dueAt; t.remindAt = remindAt; t.repeat = repeat; t.order = System.currentTimeMillis();
                        Db.get(requireContext()).insertTaskAsync(t, () -> {
                            if (setRem) ReminderScheduler.schedule(requireContext(), t);
                            listenDay();
                        });
                    } else {
                        existing.title = title; existing.category = category;
                        existing.dueAt = dueAt; existing.remindAt = remindAt; existing.repeat = repeat;
                        Db.get(requireContext()).updateTaskCoreAsync(existing, () -> {
                            ReminderScheduler.cancel(requireContext(), existing);
                            if (setRem && remindAt != null && !existing.done) ReminderScheduler.schedule(requireContext(), existing);
                            listenDay();
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void pickDate(TextInputEditText etDate, TextInputEditText etTime) {
        Calendar now = Calendar.getInstance();
        new android.app.DatePickerDialog(requireContext(), (v, y, m, d) -> {
            Calendar c = Calendar.getInstance();
            c.set(y, m, d, 0, 0, 0);
            etDate.setText(fmtDate(c.getTimeInMillis()));
            if (textOf(etTime).isEmpty()) etTime.setText(fmtTime(nextFullHour(System.currentTimeMillis())));
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void pickTime(TextInputEditText etDate, TextInputEditText etTime) {
        Calendar now = Calendar.getInstance();
        new android.app.TimePickerDialog(requireContext(), (v, h, min) -> {
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, h);
            c.set(Calendar.MINUTE, min);
            if (textOf(etDate).isEmpty()) etDate.setText(fmtDate(System.currentTimeMillis()));
            etTime.setText(fmtTime(c.getTimeInMillis()));
        }, now.get(Calendar.HOUR_OF_DAY), 0, DateFormat.is24HourFormat(requireContext())).show();
    }

    private long[] dayRange(long any) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(any);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long s = c.getTimeInMillis(); c.add(Calendar.DAY_OF_YEAR, 1); long e = c.getTimeInMillis();
        return new long[]{s, e};
    }

    private long nextFullHour(long base) { Calendar c = Calendar.getInstance(); c.setTimeInMillis(base); c.set(Calendar.MINUTE,0); c.set(Calendar.SECOND,0); c.set(Calendar.MILLISECOND,0); c.add(Calendar.HOUR_OF_DAY,1); return c.getTimeInMillis(); }
    private long parseDateTime(String d, String t){
        String pattern = DateFormat.is24HourFormat(requireContext()) ? "yyyy-MM-dd HH:mm" : "yyyy-MM-dd h:mm a";
        try {
            return new SimpleDateFormat(pattern, Locale.US).parse(d+" "+t).getTime();
        } catch(Exception e){
            return 0L;
        }
    }
    private String fmtDate(long ms){ return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ms)); }
    private String fmtTime(long ms){
        String pattern = DateFormat.is24HourFormat(requireContext()) ? "HH:mm" : "h:mm a";
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(ms));
    }
    private String fmt(long ms){
        String pattern = DateFormat.is24HourFormat(requireContext()) ? "yyyy-MM-dd HH:mm" : "yyyy-MM-dd h:mm a";
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(ms));
    }
    private String displayRepeat(String r){ if (r==null) return "None"; switch(r){ case "daily": return "Daily"; case "weekly": return "Weekly"; case "monthly": return "Monthly"; default: return "None"; } }
    private String mapRepeat(String disp){ if (disp==null) return "none"; switch(disp.toLowerCase()){ case "daily": return "daily"; case "weekly": return "weekly"; case "monthly": return "monthly"; default: return "none"; } }
    private String textOf(android.widget.TextView et){ return et.getText()==null ? "" : et.getText().toString().trim(); }
    private void toast(String m){ Toast.makeText(requireContext(), m, Toast.LENGTH_SHORT).show(); }
}