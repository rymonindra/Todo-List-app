package com.example.todo.models;

public class Routine {
    public String id;
    public String title;
    public String category;
    public int timeMinutes;       // minutes from midnight
    public boolean remind;        // 0/1
    public int daysMask;          // Sun..Sat => bits 0..6
    public long createdAt;
    public Integer lastDoneEpoch; // nullable, days since epoch
}