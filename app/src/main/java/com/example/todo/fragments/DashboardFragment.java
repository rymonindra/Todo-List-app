package com.example.todo.fragments;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.todo.R;
import com.example.todo.db.Db;
import com.example.todo.models.Task;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Description;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DashboardFragment extends Fragment {

    private BarChart barWeekly;
    private PieChart pieCats;
    private TextView tvCompleted, tvPending;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_dashboard, container, false);
        barWeekly = v.findViewById(R.id.barWeekly);
        pieCats   = v.findViewById(R.id.pieCats);
        tvCompleted = v.findViewById(R.id.tvKpiCompleted);
        tvPending   = v.findViewById(R.id.tvKpiPending);
        load();
        return v;
    }

    private void load() {
        Db.get(requireContext()).getTasksAllAsync(tasks ->
                requireActivity().runOnUiThread(() -> render(tasks)));
    }

    private void render(List<Task> tasks) {
        if (tasks == null) tasks = new ArrayList<>();

        // Normalize to midnight for today
        Calendar c = Calendar.getInstance();
        setToStartOfDay(c);
        long todayStart = c.getTimeInMillis();

        // Last 7 days range (including today): [start7, end7)
        Calendar c7 = (Calendar) c.clone();
        c7.add(Calendar.DAY_OF_YEAR, -6);
        long start7 = c7.getTimeInMillis();
        long end7 = todayStart + 24L * 3600_000L;

        // Last 30 days range: [start30, end30)
        Calendar c30 = (Calendar) c.clone();
        c30.add(Calendar.DAY_OF_YEAR, -29);
        long start30 = c30.getTimeInMillis();
        long end30 = end7;

        int[] perDay = new int[7]; // Mon..Sun or locale's week? We'll label by actual dates.
        Map<String, Integer> cats = new LinkedHashMap<>();
        int completed = 0, pending = 0;

        for (Task t : tasks) {
            if (t.done) {
                completed++;
                if (t.completedAt != null && t.completedAt >= start7 && t.completedAt < end7) {
                    int idx = dayIndex(start7, t.completedAt);
                    if (idx >= 0 && idx < 7) perDay[idx]++;
                }
                if (t.completedAt != null && t.completedAt >= start30 && t.completedAt < end30) {
                    String cat = (t.category != null && !t.category.isEmpty()) ? t.category : "Other";
                    cats.put(cat, cats.getOrDefault(cat, 0) + 1);
                }
            } else {
                pending++;
            }
        }

        drawBar(perDay, start7);
        drawPie(cats);
        tvCompleted.setText("Completed: " + completed);
        tvPending.setText("Pending: " + pending);
    }

    private void drawBar(int[] perDay, long startMs) {
        // Entries
        List<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < 7; i++) entries.add(new BarEntry(i, perDay[i]));

        BarDataSet set = new BarDataSet(entries, "Completed per day");
        // Use a solid color for maximum compatibility across chart versions
        set.setColor(getColor(R.color.chart_primary));
        set.setValueTextSize(16f);
        set.setValueTextColor(Color.DKGRAY);

        BarData data = new BarData(set);
        data.setBarWidth(0.6f);
        barWeekly.setData(data);

        // X-axis labels: actual dates (EEE)
        String[] labels = new String[7];
        SimpleDateFormat df = new SimpleDateFormat("EEE", Locale.getDefault());
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(startMs);
        for (int i = 0; i < 7; i++) {
            labels[i] = df.format(c.getTime());
            c.add(Calendar.DAY_OF_YEAR, 1);
        }

        XAxis x = barWeekly.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setValueFormatter(new IndexAxisValueFormatter(labels));
        x.setTextSize(12f);

        barWeekly.getAxisLeft().setAxisMinimum(0f);
        barWeekly.getAxisLeft().setGranularity(1f);
        barWeekly.getAxisLeft().enableGridDashedLine(10f, 10f, 0f);
        barWeekly.getAxisRight().setEnabled(false);

        barWeekly.getLegend().setEnabled(true);

        Description d = new Description();
        d.setText("");
        barWeekly.setDescription(d);
        barWeekly.setDrawGridBackground(false);
        barWeekly.animateY(900, com.github.mikephil.charting.animation.Easing.EaseInOutQuad);
        barWeekly.invalidate();
    }

    private void drawPie(Map<String, Integer> cat) {
        List<PieEntry> entries = new ArrayList<>();
        if (cat == null || cat.isEmpty()) {
            // Avoid empty pie crash: show placeholder
            entries.add(new PieEntry(1f, "No data"));
        } else {
            for (Map.Entry<String, Integer> e : cat.entrySet()) {
                if (e.getValue() != null && e.getValue() > 0) {
                    entries.add(new PieEntry(e.getValue(), e.getKey()));
                }
            }
            if (entries.isEmpty()) entries.add(new PieEntry(1f, "No data"));
        }

        PieDataSet set = new PieDataSet(entries, "");
        set.setSliceSpace(2f);
        set.setColors(new int[]{
                Color.parseColor("#4CAF50"), // green
                Color.parseColor("#03A9F4"), // light blue
                Color.parseColor("#FF9800"), // orange
                Color.parseColor("#9C27B0"), // purple
                Color.parseColor("#F44336"), // red
                Color.parseColor("#795548")  // brown
        });
        set.setYValuePosition(PieDataSet.ValuePosition.OUTSIDE_SLICE);
        set.setXValuePosition(PieDataSet.ValuePosition.OUTSIDE_SLICE);
        set.setValueLinePart1Length(0.6f);
        set.setValueLinePart2Length(0.3f);
        set.setValueLineColor(Color.DKGRAY);

        PieData data = new PieData(set);
        data.setDrawValues(true);
        data.setValueTextSize(12f);
        data.setValueTextColor(Color.DKGRAY);

        // Percent display (values are counts, library will compute percentages when enabled)
        pieCats.setUsePercentValues(true);
        data.setValueFormatter(new PercentFormatter(pieCats));

        pieCats.setData(data);
        pieCats.setDrawEntryLabels(false);
        pieCats.setHoleRadius(58f);
        pieCats.setTransparentCircleRadius(62f);
        pieCats.setHoleColor(Color.TRANSPARENT);
        pieCats.setCenterText("Last 30 days");
        pieCats.setCenterTextSize(14f);

        pieCats.getLegend().setEnabled(true);
        pieCats.getLegend().setVerticalAlignment(com.github.mikephil.charting.components.Legend.LegendVerticalAlignment.BOTTOM);
        pieCats.getLegend().setHorizontalAlignment(com.github.mikephil.charting.components.Legend.LegendHorizontalAlignment.CENTER);
        pieCats.getLegend().setWordWrapEnabled(true);

        pieCats.getDescription().setEnabled(false);
        pieCats.animateY(900, com.github.mikephil.charting.animation.Easing.EaseInOutQuad);
        pieCats.invalidate();
    }

    private void setToStartOfDay(Calendar c) {
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
    }

    private int dayIndex(long startMs, long when) {
        long diff = when - startMs;
        return (int) Math.floor(diff / (24d * 60 * 60 * 1000));
    }

    private int getColor(int res) {
        return ContextCompat.getColor(requireContext(), res);
    }
}