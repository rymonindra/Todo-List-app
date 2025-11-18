package com.example.todo.fragments;

import android.os.Bundle;
import android.view.*;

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

public class CompletedTasksFragment extends Fragment implements ToDoActivity.Searchable {

    private androidx.recyclerview.widget.RecyclerView rv;
    private TaskAdapter adapter;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_completed_tasks, container, false);
        rv = v.findViewById(R.id.rvCompleted);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));

        adapter = new TaskAdapter(new TaskAdapter.Listener() {
            @Override public void onTaskChecked(Task t, boolean isChecked) { /* ignore */ }
            @Override public void onTaskLongPressed(Task t) { delete(t); }
            @Override public void onTaskShare(Task t) {}
            @Override public void onTaskClick(Task t) {}
        });
        rv.setAdapter(adapter);

        SwipeDecorator.attach(rv, false, new SwipeDecorator.Callbacks() {
                    @Override public boolean onMove(int from, int to) { return false; }
                    @Override public void onSwiped(int pos, boolean toRight) {
                        Task t = adapter.getItemAt(pos);
                        if (t == null) return;
                        if (toRight) {
                            Db.get(requireContext()).updateTaskDoneAsync(t.id, false, null, CompletedTasksFragment.this::load);
                            adapter.notifyItemChanged(pos);
                        } else {
                            delete(t);
                            adapter.notifyItemChanged(pos);
                        }
                    }
                }, requireContext().getColor(R.color.swipe_complete),
                requireContext().getDrawable(R.drawable.ic_undo_white_24),
                requireContext().getColor(R.color.swipe_delete),
                requireContext().getDrawable(R.drawable.ic_delete_white_24));

        load();
        return v;
    }

    private void delete(Task t) {
        ReminderScheduler.cancel(requireContext(), t);
        Db.get(requireContext()).deleteTaskAsync(t.id, this::load);
    }

    private void load() {
        Db.get(requireContext()).getCompletedAsync(list ->
                requireActivity().runOnUiThread(() -> adapter.submit(list)));
    }

    @Override public void onSearchQuery(String q) { if (adapter != null) adapter.setQuery(q); }
}