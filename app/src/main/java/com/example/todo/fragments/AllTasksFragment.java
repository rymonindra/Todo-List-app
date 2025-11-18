package com.example.todo.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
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

public class AllTasksFragment extends Fragment implements ToDoActivity.Searchable {

    private androidx.recyclerview.widget.RecyclerView rv;
    private FloatingActionButton fab;
    private TaskAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_all_tasks, container, false);
        rv = v.findViewById(R.id.rvTasks);
        fab = v.findViewById(R.id.fabAdd);

        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TaskAdapter(new TaskAdapter.Listener() {
            @Override public void onTaskChecked(Task t, boolean isChecked) {
                Db.get(requireContext()).updateTaskDoneAsync(t.id, isChecked, isChecked ? System.currentTimeMillis() : null, () -> {
                    if (isChecked) ReminderScheduler.cancel(requireContext(), t);
                    else if (t.remindAt != null) ReminderScheduler.schedule(requireContext(), t);
                    loadTasks();
                });
            }
            @Override public void onTaskLongPressed(Task t) { confirmDelete(t); }
            @Override public void onTaskShare(Task t) {
                String body = "Task: " + t.title
                        + (t.category != null && !t.category.isEmpty() ? " (" + t.category + ")" : "")
                        + (t.dueAt > 0 ? "\nDue: " + fmt(t.dueAt) : "")
                        + (t.done ? "\nStatus: Done" : "\nStatus: Not done");
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, body);
                startActivity(Intent.createChooser(share, "Share task"));
            }
            @Override public void onTaskClick(Task t) { showTaskDialog(t, t.dueAt); }
        });
        rv.setAdapter(adapter);

        SwipeDecorator.attach(
                rv, true,
                new SwipeDecorator.Callbacks() {
                    @Override public boolean onMove(int from, int to) {
                        if (!adapter.isQueryEmpty()) return false;
                        adapter.onItemMove(from, to);
                        persistOrderDebounced();
                        return true;
                    }
                    @Override public void onSwiped(int pos, boolean toRight) {
                        Task t = adapter.getItemAt(pos);
                        if (t == null) return;
                        if (toRight) {
                            boolean newDone = !t.done;
                            Db.get(requireContext()).updateTaskDoneAsync(t.id, newDone, newDone ? System.currentTimeMillis() : null, () -> {
                                if (newDone) ReminderScheduler.cancel(requireContext(), t);
                                else if (t.remindAt != null) ReminderScheduler.schedule(requireContext(), t);
                                loadTasks();
                            });
                        } else {
                            confirmDelete(t);
                            adapter.notifyItemChanged(pos);
                        }
                    }
                },
                requireContext().getColor(R.color.swipe_complete),
                requireContext().getDrawable(R.drawable.ic_check_white_24),
                requireContext().getColor(R.color.swipe_delete),
                requireContext().getDrawable(R.drawable.ic_delete_white_24)
        );

        fab.setOnClickListener(v1 -> showTaskDialog(null, nextFullHour(System.currentTimeMillis())));
        loadTasks();
        return v;
    }

    private final Runnable persistOrder = () -> {
        if (!isAdded()) return;
        Db.get(requireContext()).updateOrdersBatchAsync(adapter.getCurrentItems());
    };
    private void persistOrderDebounced() {
        rv.removeCallbacks(persistOrder);
        rv.postDelayed(persistOrder, 350);
    }

    private void confirmDelete(Task t) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Delete task?")
                .setMessage(t.title)
                .setPositiveButton("Delete", (d, w) -> {
                    ReminderScheduler.cancel(requireContext(), t);
                    Db.get(requireContext()).deleteTaskAsync(t.id, this::loadTasks);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadTasks() {
        Db.get(requireContext()).getTasksAllAsync(tasks ->
                requireActivity().runOnUiThread(() -> adapter.submit(tasks)));
    }

    @Override public void onSearchQuery(String q) { if (adapter != null) adapter.setQuery(q); }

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

        new AlertDialog.Builder(requireContext())
                .setTitle(existing == null ? "Add task" : "Edit task")
                .setView(view)
                .setPositiveButton("Save", (d, w) -> {
                    String title = textOf(etTitle);
                    if (title.isEmpty()) { toast("Title required"); return; }
                    String category = textOf(etCategory);
                    long dueAt = parseDateTime(textOf(etDate), textOf(etTime));
                    if (dueAt == 0L) dueAt = prefillDueAt;
                    String repeat = mapRepeat(textOf(etRepeat));
                    Long remindAt = cbRem.isChecked() ? dueAt : null;

                    if (existing == null) {
                        Task t = new Task();
                        t.title = title; t.category = category;
                        t.done = false; t.createdAt = System.currentTimeMillis();
                        t.dueAt = dueAt; t.remindAt = remindAt; t.repeat = repeat; t.order = System.currentTimeMillis();
                        Db.get(requireContext()).insertTaskAsync(t, () -> {
                            if (remindAt != null) ReminderScheduler.schedule(requireContext(), t);
                            loadTasks();
                        });
                    } else {
                        existing.title = title; existing.category = category; existing.dueAt = dueAt; existing.remindAt = remindAt; existing.repeat = repeat;
                        Db.get(requireContext()).updateTaskCoreAsync(existing, () -> {
                            ReminderScheduler.cancel(requireContext(), existing);
                            if (remindAt != null && !existing.done) ReminderScheduler.schedule(requireContext(), existing);
                            loadTasks();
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
            c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, min);
            if (textOf(etDate).isEmpty()) etDate.setText(fmtDate(System.currentTimeMillis()));
            etTime.setText(fmtTime(c.getTimeInMillis()));
        }, now.get(Calendar.HOUR_OF_DAY), 0, DateFormat.is24HourFormat(requireContext())).show();
    }

    private long nextFullHour(long base) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(base); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.HOUR_OF_DAY, 1); return c.getTimeInMillis();
    }

    private long parseDateTime(String d, String t) {
        String pattern;
        if (DateFormat.is24HourFormat(requireContext())) {
            pattern = "yyyy-MM-dd HH:mm";
        } else {
            pattern = "yyyy-MM-dd hh:mm a";
        }
        try { return new SimpleDateFormat(pattern, Locale.US).parse(d + " " + t).getTime(); }
        catch (Exception e) { return 0L; }
    }
    private String fmtDate(long ms){ return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ms)); }
    private String fmtTime(long ms){
        String pattern = DateFormat.is24HourFormat(requireContext()) ? "HH:mm" : "hh:mm a";
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(ms));
    }
    private String fmt(long ms){
        String pattern = DateFormat.is24HourFormat(requireContext()) ? "yyyy-MM-dd HH:mm" : "yyyy-MM-dd hh:mm a";
        return new SimpleDateFormat(pattern, Locale.US).format(new Date(ms));
    }
    private String mapRepeat(String disp){ if (disp==null) return "none"; switch(disp.toLowerCase()) { case "daily": return "daily"; case "weekly": return "weekly"; case "monthly": return "monthly"; default: return "none"; } }
    private String displayRepeat(String r){ if (r==null) return "None"; switch(r){ case "daily": return "Daily"; case "weekly": return "Weekly"; case "monthly": return "Monthly"; default: return "None"; } }
    private String textOf(android.widget.TextView et){ return et.getText()==null ? "" : et.getText().toString().trim(); }
    private void toast(String m){ Toast.makeText(requireContext(), m, Toast.LENGTH_SHORT).show(); }
}