package com.example.todo.fragments;

import android.os.Bundle;
import android.view.*;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.todo.R;
import com.example.todo.adapters.TaskAdapter;
import com.example.todo.db.Db;
import com.example.todo.models.Task;
import com.example.todo.reminders.ReminderScheduler;

public class RemindersFragment extends Fragment {

    private androidx.recyclerview.widget.RecyclerView rv;
    private TaskAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_reminders, container, false);
        rv = v.findViewById(R.id.rvReminders);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));

        adapter = new TaskAdapter(new TaskAdapter.Listener() {
            @Override public void onTaskChecked(Task task, boolean isChecked) {}
            @Override public void onTaskLongPressed(Task task) {
                ReminderScheduler.cancel(requireContext(), task);
                task.remindAt = null;
                Db.get(requireContext()).updateTaskCoreAsync(task, RemindersFragment.this::load);
            }
            @Override public void onTaskShare(Task task) {}
            @Override public void onTaskClick(Task task) {}
        });
        rv.setAdapter(adapter);

        load();
        return v;
    }

    private void load() {
        long now = System.currentTimeMillis();
        Db.get(requireContext()).getUpcomingRemindersAsync(now, list ->
                requireActivity().runOnUiThread(() -> adapter.submit(list)));
    }
}