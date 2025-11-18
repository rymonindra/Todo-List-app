package com.example.todo.adapters;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.todo.R;
import com.example.todo.models.Task;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.VH> {

    public void setRequireCompleteDetails(boolean b) {
    }

    public interface Listener {
        void onTaskChecked(Task task, boolean isChecked);
        void onTaskLongPressed(Task task);
        void onTaskShare(Task task);
        void onTaskClick(Task task);
    }

    private final Listener listener;
    private final List<Task> all = new ArrayList<>();
    private final List<Task> filtered = new ArrayList<>();
    private String query = "";

    public TaskAdapter(Listener listener) {
        this.listener = listener;
        setHasStableIds(true);
    }

    public void submit(List<Task> items) {
        all.clear();
        if (items != null) all.addAll(items);
        applyFilter();
    }

    public void setQuery(String q) {
        query = q == null ? "" : q.trim().toLowerCase(Locale.US);
        applyFilter();
    }

    public boolean isQueryEmpty() { return query.isEmpty(); }
    public Task getItemAt(int pos) { return pos >= 0 && pos < filtered.size() ? filtered.get(pos) : null; }
    public List<Task> getCurrentItems() { return new ArrayList<>(filtered); }

    public void onItemMove(int from, int to) {
        if (from == to) return;
        Collections.swap(filtered, from, to);
        notifyItemMoved(from, to);
        // mirror into 'all'
        Task a = filtered.get(to), b = filtered.get(from);
        int idxA = indexOf(all, a), idxB = indexOf(all, b);
        if (idxA >= 0 && idxB >= 0) Collections.swap(all, idxA, idxB);
    }

    private int indexOf(List<Task> list, Task t) {
        for (int i = 0; i < list.size(); i++) {
            Task x = list.get(i);
            if (x != null && x.id != null && x.id.equals(t.id)) return i;
        }
        return -1;
    }

    private void applyFilter() {
        filtered.clear();
        if (query.isEmpty()) filtered.addAll(all);
        else {
            for (Task t : all) {
                String hay = ((t.title != null ? t.title : "") + " " + (t.category != null ? t.category : "")).toLowerCase(Locale.US);
                if (hay.contains(query)) filtered.add(t);
            }
        }
        notifyDataSetChanged();
    }

    @Override public long getItemId(int position) {
        Task t = filtered.get(position);
        return t != null && t.id != null ? (t.id.hashCode() & 0xffffffffL) : RecyclerView.NO_ID;
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task, parent, false);
        return new VH(v);
    }

    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        Task t = filtered.get(pos);
        String text = t.title;
        // The user can choose to not specify the category, which means the category will be null
        if (t.category != null && !t.category.trim().isEmpty()) text += "  ·  " + t.category;
        h.tvText.setText(text);
        h.tvText.setPaintFlags(t.done ? (h.tvText.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG)
                : (h.tvText.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG)));

        h.cbDone.setOnCheckedChangeListener(null);
        h.cbDone.setChecked(t.done);
        h.cbDone.setOnCheckedChangeListener((b, checked) -> listener.onTaskChecked(t, checked));

        h.itemView.setOnClickListener(v -> listener.onTaskClick(t));
        h.itemView.setOnLongClickListener(v -> { listener.onTaskLongPressed(t); return true; });
        h.btnShare.setOnClickListener(v -> listener.onTaskShare(t));
    }

    @Override public int getItemCount() {
        return filtered.size(); }

    static class VH extends RecyclerView.ViewHolder {
        CheckBox cbDone;
        TextView tvText;
        ImageButton btnShare;
        VH(@NonNull View itemView) {
            super(itemView);
            cbDone = itemView.findViewById(R.id.cbDone);
            tvText = itemView.findViewById(R.id.tvText);
            btnShare = itemView.findViewById(R.id.btnShare);
        }
    }
}