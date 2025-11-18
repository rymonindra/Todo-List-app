package com.example.todo.models;

public class Task {
    public String id;

    public String title;
    public String category;
    public boolean done;
    public long createdAt;
    public long dueAt;
    public Long remindAt;    // nullable
    public String repeat;    // "none","daily","weekly","monthly"
    public Long order;       // sortOrder in DB
    public Long completedAt; // nullable
}