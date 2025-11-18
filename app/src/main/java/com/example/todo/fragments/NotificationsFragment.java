package com.example.todo.fragments;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.fragment.app.Fragment;

import com.example.todo.R;

public class NotificationsFragment extends Fragment {
    private static final String CHANNEL_ID = "todo_reminders";

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_notifications, container, false);
        TextView tv = v.findViewById(R.id.tvStatus);
        Button btnSettings = v.findViewById(R.id.btnOpenSettings);
        Button btnTest = v.findViewById(R.id.btnTest);

        NotificationManager nm = (NotificationManager) requireContext().getSystemService(android.content.Context.NOTIFICATION_SERVICE);
        ensureChannel(nm);

        NotificationChannel ch = Build.VERSION.SDK_INT >= 26 ? nm.getNotificationChannel(CHANNEL_ID) : null;
        tv.setText(ch != null ? "Channel: " + ch.getName() + " (importance: " + ch.getImportance() + ")" : "Channel missing");

        btnSettings.setOnClickListener(x -> openChannelSettings());
        btnTest.setOnClickListener(x -> {
            NotificationCompat.Builder nb = new NotificationCompat.Builder(requireContext(), CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle("Test notification")
                    .setContentText("This is a test from Notifications screen")
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH);
            nm.notify((int) System.currentTimeMillis(), nb.build());
        });

        return v;
    }

    private void ensureChannel(NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Todo Reminders", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(ch);
    }

    private void openChannelSettings() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 26) {
            i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName());
            i.putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID);
        } else {
            i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(android.net.Uri.parse("package:" + requireContext().getPackageName()));
        }
        startActivity(i);
    }
}