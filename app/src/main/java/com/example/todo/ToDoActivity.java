package com.example.todo;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;

import com.example.todo.fragments.AllTasksFragment;
import com.example.todo.fragments.CalendarFragment;
import com.example.todo.fragments.CompletedTasksFragment;
import com.example.todo.fragments.UncompletedTasksFragment;
import com.example.todo.fragments.DashboardFragment;
import com.example.todo.fragments.NotificationsFragment;
import com.example.todo.fragments.RemindersFragment;

import com.example.todo.fragments.RoutineFragment;

import com.example.todo.fragments.TodayFragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;

import com.example.todo.fragments.ProfileFragment;
import com.example.todo.profile.ProfileStore;

public class ToDoActivity extends AppCompatActivity {

    public interface Searchable { void onSearchQuery(String q); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_todo);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        DrawerLayout drawer = findViewById(R.id.drawerLayout);
        NavigationView nav = findViewById(R.id.navigationView);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.nav_drawer_open, R.string.nav_drawer_close);
        drawer.addDrawerListener(toggle); toggle.syncState();



// Populate header
        refreshHeader(nav);
// Handle menu clicks
        nav.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_profile) { showFragment(new ProfileFragment()); }
            else if (id == R.id.nav_dashboard) showFragment(new DashboardFragment());
            else if (id == R.id.nav_uncompleted) showFragment(new UncompletedTasksFragment()); // if you added earlier
            else if (id == R.id.nav_completed) showFragment(new CompletedTasksFragment());
            else if (id == R.id.nav_notifications) showFragment(new NotificationsFragment());
            else if (id == R.id.nav_reminders) showFragment(new RemindersFragment());
            drawer.closeDrawers();
            return true;
        });

        BottomNavigationView bottom = findViewById(R.id.bottomNav);
        bottom.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_all) showFragment(new AllTasksFragment());
            else if (item.getItemId() == R.id.nav_calendar) showFragment(new CalendarFragment());
            else if (item.getItemId() == R.id.nav_today) showFragment(new TodayFragment());
            else if (item.getItemId() == R.id.nav_routine) showFragment(new RoutineFragment());
            return true;
        });
        bottom.setSelectedItemId(R.id.nav_all);

        requestPostNotificationsIfNeeded();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            long last = 0;
            @Override public void handleOnBackPressed() {
                long now = System.currentTimeMillis();
                if (now - last < 1500) finish();
                else { last = now; android.widget.Toast.makeText(ToDoActivity.this, "Back again to exit", android.widget.Toast.LENGTH_SHORT).show(); }
            }
        });
    }

    private void refreshHeader(NavigationView nav) {
        View header = nav.getHeaderView(0);
        android.widget.TextView tvName = header.findViewById(R.id.tvName);
        android.widget.TextView tvSub = header.findViewById(R.id.tvSubtitle);
        com.google.android.material.imageview.ShapeableImageView ivAvatar = header.findViewById(R.id.ivAvatar);

        ProfileStore store = new ProfileStore(this);
        String name = store.getName();
        tvName.setText(name != null && !name.isEmpty() ? name : "Your name");
        tvSub.setText("Make life Easier");

        android.net.Uri photo = store.getPhotoUri();
        if (photo != null) ivAvatar.setImageURI(photo);
        else ivAvatar.setImageResource(android.R.drawable.sym_def_app_icon);
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationView nav = findViewById(R.id.navigationView);
        refreshHeader(nav);
    }





    private void requestPostNotificationsIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
            }
        }
    }

    private void showFragment(Fragment f) {
        getSupportFragmentManager().beginTransaction().replace(R.id.fragmentContainer, f).commit();
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_todo, menu);
        MenuItem searchItem = menu.findItem(R.id.action_search);
        SearchView sv = (SearchView) searchItem.getActionView();
        sv.setQueryHint("Search tasks");
        sv.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override public boolean onQueryTextSubmit(String q) { dispatchSearch(q); return true; }
            @Override public boolean onQueryTextChange(String q) { dispatchSearch(q); return true; }
        });
        return true;
    }

    private void dispatchSearch(String q) {
        Fragment f = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
        if (f instanceof Searchable) ((Searchable) f).onSearchQuery(q);
    }
}