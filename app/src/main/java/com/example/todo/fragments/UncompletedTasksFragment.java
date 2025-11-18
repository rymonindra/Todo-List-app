package com.example.todo.fragments;

import android.os.Bundle;
import android.view.*;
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

public class UncompletedTasksFragment extends Fragment implements ToDoActivity.Searchable {

    private androidx.recyclerview.widget.RecyclerView rv;
    private TaskAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_uncompleted_tasks, container, false);
        rv = v.findViewById(R.id.rvUncompleted);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));

        adapter = new TaskAdapter(new TaskAdapter.Listener() {
            @Override public void onTaskChecked(Task t, boolean isChecked) {
                // Mark complete/uncomplete
                Db.get(requireContext()).updateTaskDoneAsync(t.id, isChecked, isChecked ? System.currentTimeMillis() : null, () -> {
                    if (isChecked) ReminderScheduler.cancel(requireContext(), t);
                    else if (t.remindAt != null) ReminderScheduler.schedule(requireContext(), t);
                    load();
                });
            }
            @Override public void onTaskLongPressed(Task t) {
                // Delete
                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setTitle("Delete task?").setMessage(t.title)
                        // ...
                        .setPositiveButton("Delete", (d,w)->{
                            ReminderScheduler.cancel(requireContext(), t);
                            Db.get(requireContext()).deleteTaskAsync(t.id, UncompletedTasksFragment.this::load); // Corrected
                        })

                        .setNegativeButton("Cancel", null).show();
            }
            @Override public void onTaskShare(Task t) {
                // Optional share
                android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND);
                share.setType("text/plain");
                String body = "Task: " + t.title
                        + (t.category != null && !t.category.isEmpty() ? " (" + t.category + ")" : "")
                        + (t.dueAt > 0 ? "\nDue: " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(new java.util.Date(t.dueAt)) : "");
                share.putExtra(android.content.Intent.EXTRA_TEXT, body);
                startActivity(android.content.Intent.createChooser(share, "Share task"));
            }
            @Override public void onTaskClick(Task t) {
                // Optional: open your edit dialog if you want.
                Toast.makeText(requireContext(), "Tap-hold to delete, swipe right to complete.", Toast.LENGTH_SHORT).show();
            }
        });
        // Show ALL uncompleted tasks regardless of “complete details”
        adapter.setRequireCompleteDetails(false);
        rv.setAdapter(adapter);

        // Swipe: right = complete, left = delete
        SwipeDecorator.attach(rv, false, new SwipeDecorator.Callbacks() {
                    @Override public boolean onMove(int from, int to) { return false; }
                    @Override public void onSwiped(int pos, boolean toRight) {
                        Task t = adapter.getItemAt(pos);
                        if (t == null) return;
                        if (toRight) {
                            Db.get(requireContext()).updateTaskDoneAsync(t.id, true, System.currentTimeMillis(), () -> {
                                ReminderScheduler.cancel(requireContext(), t);
                                load();
                            });
                            adapter.notifyItemChanged(pos);
                        } else {
                            new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                    .setTitle("Delete task?").setMessage(t.title)
                                    .setPositiveButton("Delete", (d,w)->{
                                        ReminderScheduler.cancel(requireContext(), t);
                                        Db.get(requireContext()).deleteTaskAsync(t.id, UncompletedTasksFragment.this::load);
                                    })
                                    .setNegativeButton("Cancel", (d,w)-> adapter.notifyItemChanged(pos))
                                    .show();
                        }
                    }
                }, requireContext().getColor(R.color.swipe_complete),
                requireContext().getDrawable(android.R.drawable.checkbox_on_background),
                requireContext().getColor(R.color.swipe_delete),
                requireContext().getDrawable(android.R.drawable.ic_menu_delete));

        load();
        return v;
    }

    private void load() {
        Db.get(requireContext()).getUncompletedAsync(list ->
                requireActivity().runOnUiThread(() -> adapter.submit(list)));
    }

    @Override public void onSearchQuery(String q) {
        if (adapter != null) adapter.setQuery(q);
    }
}