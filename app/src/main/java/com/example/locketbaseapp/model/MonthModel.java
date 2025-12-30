package com.example.locketbaseapp.model;

import java.util.List;

public class MonthModel {
    public int month;
    public int year;
    public List<DayModel> days;

    public MonthModel(int month, int year, List<DayModel> days) {
        this.month = month;
        this.year = year;
        this.days = days;
    }
}

