package com.example.todo.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.todo.R;
import com.example.todo.models.Routine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RoutineAdapter extends RecyclerView.Adapter<RoutineAdapter.VH> {

    public interface Listener {
        void onChecked(Routine r, boolean checked);
        void onEdit(Routine r);
        void onLongPress(Routine r);
    }

    private final Listener listener;
    private final List<Routine> items = new ArrayList<>();
    private final int todayEpoch = (int) Math.floor(System.currentTimeMillis() / 86_400_000d);

    public RoutineAdapter(Listener l) { this.listener = l; }

    public void submit(List<Routine> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_routine, parent, false);
        return new VH(v);
    }
    @Override public void onBindViewHolder(@NonNull VH h, int pos) {
        Routine r = items.get(pos);
        h.tvTitle.setText(r.title);

        if (r.category != null && !r.category.isEmpty()) {
            h.tvCategory.setText(r.category);
            h.tvCategory.setVisibility(View.VISIBLE);
        } else {
            // Hide the category view if it's empty to prevent extra spacing
            h.tvCategory.setVisibility(View.GONE);
        }


        int hour = r.timeMinutes / 60;
        int minute = r.timeMinutes % 60;
        String ampm = hour < 12 ? "AM" : "PM";
        hour = hour % 12;
        if (hour == 0) hour = 12;

        String sub = String.format(Locale.US, "%d:%02d %s", hour, minute, ampm)
                + " · " + daysShort(r.daysMask)
                + (r.remind ? " · 🔔" : "");
        h.tvSub.setText(sub);



        boolean doneToday = (r.lastDoneEpoch != null && r.lastDoneEpoch == todayEpoch);
        h.cbDone.setOnCheckedChangeListener(null);
        h.cbDone.setChecked(doneToday);
        h.cbDone.setOnCheckedChangeListener((b, checked) -> {
            listener.onChecked(r, checked);
            Context ctx = h.itemView.getContext();
            Toast.makeText(ctx, (checked ? "Done" : "Not done") + " for today", Toast.LENGTH_SHORT).show();
        });
        h.btnEdit.setOnClickListener(v -> listener.onEdit(r));
        h.itemView.setOnLongClickListener(v -> {
            listener.onLongPress(r); Toast.makeText(v.getContext(), "Long press to delete", Toast.LENGTH_SHORT).show(); return true;
        });
    }

    @Override public int getItemCount() { return items.size(); }

    private String daysShort(int mask) {
        String[] names = {"Sun","Mon","Tue","Wed","Thu","Fri","Sat"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((mask & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(' ');
                sb.append(names[i]);
            }
        }
        return sb.length() == 0 ? "—" : sb.toString();
    }

    static class VH extends RecyclerView.ViewHolder {
        CheckBox cbDone; TextView tvTitle; TextView tvCategory; TextView tvSub; ImageButton btnEdit;
        VH(@NonNull View itemView) {
            super(itemView);
            cbDone = itemView.findViewById(R.id.cbDone);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvSub = itemView.findViewById(R.id.tvSub);
            btnEdit = itemView.findViewById(R.id.btnEdit);
        }
    }
}